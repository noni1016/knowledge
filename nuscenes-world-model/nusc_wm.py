"""
nusc_wm.py — shared library for the nuScenes-based world model project.

This is the "real data" sibling of ../fsd-world-model-toy/wm_toy.py. The
model architecture (CamEncoder / WorldModel / CamDecoder) is intentionally
almost identical — only NUM_CAMS changed (3 -> 6, nuScenes' full surround
rig) — so everything learned in the toy project transfers directly.

What's actually new here is the DATA side:
  - NuscSequenceDataset: lazy-loading torch Dataset that reads real
    multi-camera JPEGs + CAN-bus vehicle signals out of a nuScenes
    (v1.0-mini) dataroot, instead of a synthetic simulator.

IMPORTANT — this module assumes you have already:
  1. Registered at https://www.nuscenes.org and downloaded v1.0-mini
     + the CAN bus expansion (see 00_overview_and_data_access.ipynb).
  2. Extracted them into one dataroot with this layout:
       <dataroot>/maps, samples, sweeps, v1.0-mini, can_bus

Nothing in this file downloads data or phones home.
"""
from __future__ import annotations

import bisect
import warnings
from dataclasses import dataclass
from typing import Dict, List, Optional, Sequence, Tuple

import numpy as np
import torch
import torch.nn as nn
from PIL import Image

# --------------------------------------------------------------------------
# Config shared across notebooks
# --------------------------------------------------------------------------

# nuScenes' 6-camera surround rig, in a fixed canonical order.
CAM_CHANNELS = [
    "CAM_FRONT", "CAM_FRONT_RIGHT", "CAM_BACK_RIGHT",
    "CAM_BACK", "CAM_BACK_LEFT", "CAM_FRONT_LEFT",
]
NUM_CAMS = len(CAM_CHANNELS)   # 6
CAM_H, CAM_W = 64, 64           # heavy downsize from native 1600x900 — plenty for this architecture
ACTION_DIM = 2                  # (steering, throttle) — see note in get_scene_can_signals()

# Candidate field names for the CAN bus 'vehicle_monitor' message. nuScenes'
# can_bus schema has historically used these keys, but we don't hard-fail if
# they differ — see get_scene_can_signals() below. ALWAYS sanity-check this
# against your own installed devkit with notebook 01's key-discovery cell.
STEERING_FIELD_CANDIDATES = ["steering", "steering_angle"]
THROTTLE_FIELD_CANDIDATES = ["throttle", "vehicle_speed", "speed"]
CAN_TIME_FIELD = "utime"  # microsecond timestamps, standard across nuScenes CAN messages


# --------------------------------------------------------------------------
# CAN bus alignment helpers
# --------------------------------------------------------------------------

def discover_can_fields(msgs: List[dict]) -> List[str]:
    """Print-and-return the numeric field names available in a list of CAN
    messages (e.g. from NuScenesCanBus.get_messages(scene, 'vehicle_monitor')).
    Run this once in notebook 01 before trusting STEERING/THROTTLE_FIELD_CANDIDATES."""
    if not msgs:
        return []
    numeric_fields = [k for k, v in msgs[0].items() if isinstance(v, (int, float))]
    return numeric_fields


def _pick_field(msg: dict, candidates: List[str]) -> float:
    for name in candidates:
        if name in msg:
            return float(msg[name])
    return 0.0


def align_can_to_timestamps(can_msgs: List[dict], timestamps_us: Sequence[int]) -> np.ndarray:
    """For each target timestamp (microseconds, same epoch as nuScenes sample
    timestamps), find the nearest CAN message by time and extract
    (steering, throttle)-like fields. Returns float32 array (len(timestamps), ACTION_DIM).

    CAN messages arrive at ~100Hz; keyframes are sampled at ~2Hz, so nearest-
    neighbor matching (rather than interpolation) is a reasonable first cut.
    """
    if not can_msgs:
        warnings.warn("No CAN messages for this scene — returning zeros. "
                       "Check that the can_bus expansion is installed.")
        return np.zeros((len(timestamps_us), ACTION_DIM), dtype=np.float32)

    can_times = [m[CAN_TIME_FIELD] for m in can_msgs]
    out = np.zeros((len(timestamps_us), ACTION_DIM), dtype=np.float32)
    for i, t in enumerate(timestamps_us):
        idx = bisect.bisect_left(can_times, t)
        idx = min(max(idx, 0), len(can_times) - 1)
        # also check idx-1 in case it's actually closer
        if idx > 0 and abs(can_times[idx - 1] - t) < abs(can_times[idx] - t):
            idx -= 1
        msg = can_msgs[idx]
        steer = _pick_field(msg, STEERING_FIELD_CANDIDATES)
        throttle = _pick_field(msg, THROTTLE_FIELD_CANDIDATES)
        out[i] = [steer, throttle]
    return out


# --------------------------------------------------------------------------
# Dataset
# --------------------------------------------------------------------------

@dataclass
class SceneWindow:
    scene_name: str
    sample_tokens: List[str]   # length T, consecutive keyframes


def build_scene_windows(nusc, T: int = 10, stride: Optional[int] = None) -> List[SceneWindow]:
    """Walk every scene in `nusc` and chop its keyframe chain into
    non-overlapping (or strided) windows of length T sample tokens each."""
    stride = stride or T
    windows: List[SceneWindow] = []
    for scene in nusc.scene:
        tokens = []
        sample_token = scene["first_sample_token"]
        while sample_token:
            tokens.append(sample_token)
            sample_token = nusc.get("sample", sample_token)["next"]
        for start in range(0, max(1, len(tokens) - T + 1), stride):
            chunk = tokens[start:start + T]
            if len(chunk) == T:
                windows.append(SceneWindow(scene["name"], chunk))
    return windows


class NuscSequenceDataset(torch.utils.data.Dataset):
    """One item = one (T, NUM_CAMS, 3, CAM_H, CAM_W) frame sequence + the
    matching (T, ACTION_DIM) CAN-bus action sequence, lazily loaded from disk
    (unlike the toy project's WMSequenceDataset, which pre-generates
    everything in memory — real JPEGs are too big for that).

    Parameters
    ----------
    nusc : nuscenes.nuscenes.NuScenes
        Already-constructed devkit handle (e.g. NuScenes(version='v1.0-mini', dataroot=...)).
    can_bus : nuscenes.can_bus.can_bus_api.NuScenesCanBus
        Already-constructed CAN bus handle (NuScenesCanBus(dataroot=...)).
    windows : List[SceneWindow]
        Output of build_scene_windows().
    """

    def __init__(self, nusc, can_bus, windows: List[SceneWindow]):
        self.nusc = nusc
        self.can_bus = can_bus
        self.windows = windows
        self._can_cache: Dict[str, List[dict]] = {}

    def __len__(self):
        return len(self.windows)

    def _get_can_messages(self, scene_name: str) -> List[dict]:
        if scene_name not in self._can_cache:
            try:
                msgs = self.can_bus.get_messages(scene_name, "vehicle_monitor", print_warnings=False)
            except Exception as e:  # some scenes have no CAN data at all
                warnings.warn(f"no CAN data for {scene_name}: {e}")
                msgs = []
            self._can_cache[scene_name] = msgs
        return self._can_cache[scene_name]

    def _load_cam_image(self, sample: dict, channel: str) -> np.ndarray:
        sd_token = sample["data"][channel]
        sd = self.nusc.get("sample_data", sd_token)
        img = Image.open(f"{self.nusc.dataroot}/{sd['filename']}").convert("RGB")
        img = img.resize((CAM_W, CAM_H), Image.BILINEAR)
        arr = np.asarray(img, dtype=np.float32) / 255.0   # (H, W, 3)
        return np.transpose(arr, (2, 0, 1))                # (3, H, W)

    def __getitem__(self, idx):
        window = self.windows[idx]
        T = len(window.sample_tokens)
        frames = np.zeros((T, NUM_CAMS, 3, CAM_H, CAM_W), dtype=np.float32)
        timestamps = []

        for t, token in enumerate(window.sample_tokens):
            sample = self.nusc.get("sample", token)
            timestamps.append(sample["timestamp"])
            for c, channel in enumerate(CAM_CHANNELS):
                frames[t, c] = self._load_cam_image(sample, channel)

        can_msgs = self._get_can_messages(window.scene_name)
        actions = align_can_to_timestamps(can_msgs, timestamps)

        return torch.from_numpy(frames), torch.from_numpy(actions)


def frame_to_uint8(img_chw: np.ndarray) -> np.ndarray:
    img = np.clip(img_chw, 0, 1)
    return (np.transpose(img, (1, 2, 0)) * 255).astype(np.uint8)


# --------------------------------------------------------------------------
# Model — identical in spirit to wm_toy.WorldModel, just NUM_CAMS=6
# --------------------------------------------------------------------------

EMBED_PER_CAM = 32
OBS_EMBED_DIM = EMBED_PER_CAM * NUM_CAMS
HIDDEN_DIM = 128


class CamEncoder(nn.Module):
    """Shared-weight CNN across all 6 cameras -> one fused observation embedding."""

    def __init__(self, embed_dim: int = EMBED_PER_CAM):
        super().__init__()
        self.net = nn.Sequential(
            nn.Conv2d(3, 16, 4, stride=2, padding=1), nn.ReLU(),   # 64 -> 32
            nn.Conv2d(16, 32, 4, stride=2, padding=1), nn.ReLU(),  # 32 -> 16
            nn.Conv2d(32, 32, 4, stride=2, padding=1), nn.ReLU(),  # 16 -> 8
            nn.Flatten(),
            nn.Linear(32 * 8 * 8, embed_dim),
        )

    def forward(self, cams: torch.Tensor) -> torch.Tensor:
        B, N, C, H, W = cams.shape
        flat = cams.reshape(B * N, C, H, W)
        emb = self.net(flat).reshape(B, N * self.net[-1].out_features)
        return emb


class CamDecoder(nn.Module):
    """Hidden state -> all NUM_CAMS (=6) images at once."""

    def __init__(self, hidden_dim: int = HIDDEN_DIM):
        super().__init__()
        self.fc = nn.Linear(hidden_dim, 32 * 8 * 8 * NUM_CAMS)
        self.deconv = nn.Sequential(
            nn.ConvTranspose2d(32, 32, 4, stride=2, padding=1), nn.ReLU(),
            nn.ConvTranspose2d(32, 16, 4, stride=2, padding=1), nn.ReLU(),
            nn.ConvTranspose2d(16, 3, 4, stride=2, padding=1), nn.Sigmoid(),
        )

    def forward(self, h: torch.Tensor) -> torch.Tensor:
        B = h.shape[0]
        x = self.fc(h).reshape(B * NUM_CAMS, 32, 8, 8)
        img = self.deconv(x).reshape(B, NUM_CAMS, 3, CAM_H, CAM_W)
        return img


class WorldModel(nn.Module):
    """Same posterior/prior recurrent world model as the toy project — see
    ../fsd-world-model-toy/wm_toy.py's WorldModel docstring for the full
    explanation. Only NUM_CAMS differs (6 vs 3), which changes OBS_EMBED_DIM."""

    def __init__(self):
        super().__init__()
        self.encoder = CamEncoder()
        self.decoder = CamDecoder()
        self.gru = nn.GRUCell(OBS_EMBED_DIM + ACTION_DIM, HIDDEN_DIM)
        self.embed_head = nn.Sequential(
            nn.Linear(HIDDEN_DIM, HIDDEN_DIM), nn.ReLU(),
            nn.Linear(HIDDEN_DIM, OBS_EMBED_DIM),
        )

    def init_hidden(self, batch_size: int, device) -> torch.Tensor:
        return torch.zeros(batch_size, HIDDEN_DIM, device=device)

    def posterior_step(self, h, frames_t, action_t):
        obs_embed = self.encoder(frames_t)
        h_new = self.gru(torch.cat([obs_embed, action_t], dim=-1), h)
        recon = self.decoder(h_new)
        return h_new, recon, obs_embed

    def prior_step(self, h, action_t):
        pred_embed = self.embed_head(h)
        h_new = self.gru(torch.cat([pred_embed, action_t], dim=-1), h)
        recon = self.decoder(h_new)
        return h_new, recon, pred_embed

    def num_params(self) -> int:
        return sum(p.numel() for p in self.parameters())
