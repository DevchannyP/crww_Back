#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
TTS Microservice - Korean Specialized
FastAPI service integrating MeloTTS and OpenVoice V2
MIT Licensed engines for commercial use
"""

import sys

# Fast path for help to avoid heavy imports/binding
if any(arg in ("-h", "--help", "help") for arg in sys.argv[1:]):
    print("Usage: python tools/tts/app_tts.py [--host 0.0.0.0] [--port 8099]")
    print("Environment: TTS_PORT (default 8099), TTS_DATA_PATH (default /data/tts)")
    sys.exit(0)

from fastapi import FastAPI, HTTPException, BackgroundTasks
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel, Field
from pathlib import Path
import subprocess, uuid, json, os, time, hashlib
import logging
from typing import List, Dict, Optional, Union
import asyncio
from concurrent.futures import ThreadPoolExecutor
import tempfile
import shutil

# Directories
BASE_DIR = Path(__file__).resolve().parent
LOG_DIR = BASE_DIR / "logs"
LOG_DIR.mkdir(parents=True, exist_ok=True)
LOG_FILE = LOG_DIR / "tts_service.log"

# Korean preprocessing imports (install on demand)
try:
    from kss import split_sentences
    KSS_AVAILABLE = True
except ImportError:
    print("⚠️ KSS not available. Install: pip install kss")
    KSS_AVAILABLE = False

try:
    from g2pk import G2p
    g2p = G2p()
    G2PK_AVAILABLE = True
except ImportError:
    print("⚠️ g2pK not available. Install: pip install g2pk")
    G2PK_AVAILABLE = False

# Setup logging
logging.basicConfig(
    level=logging.INFO,
    format='%(asctime)s - %(name)s - %(levelname)s - %(message)s',
    handlers=[
        logging.FileHandler(str(LOG_FILE)),
        logging.StreamHandler()
    ]
)
logger = logging.getLogger(__name__)

# FastAPI app
app = FastAPI(
    title="Korean TTS Microservice",
    description="MeloTTS + OpenVoice V2 Korean specialized TTS service",
    version="1.0.0"
)

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)

# Configuration
BASE_PATH = Path(os.environ.get("TTS_DATA_PATH", "/data/tts")).resolve()
BASE_PATH.mkdir(parents=True, exist_ok=True)
CACHE_PATH = BASE_PATH / "cache"
CACHE_PATH.mkdir(parents=True, exist_ok=True)

# Request models
class TtsRequest(BaseModel):
    session_id: str = Field(..., description="Session identifier")
    text: str = Field(..., description="Text to synthesize")
    engine: str = Field(default="melo", description="TTS engine: melo | openvoice")
    voice: str = Field(default="ko_standard_f", description="Voice ID")
    speed: float = Field(default=1.0, ge=0.5, le=2.0, description="Speaking speed")
    pitch: float = Field(default=0.0, ge=-20.0, le=20.0, description="Pitch adjustment")
    style: Optional[str] = Field(None, description="OpenVoice style: calm | happy | sad | angry")
    seed: Optional[int] = Field(None, description="Random seed for reproducibility")
    normalize_lufs: int = Field(default=-16, description="Target LUFS for loudness")
    enable_preprocessing: bool = Field(default=True, description="Enable Korean preprocessing")

class TtsResponse(BaseModel):
    ok: bool
    path: Optional[str] = None
    meta: Optional[Dict] = None
    error: Optional[str] = None
    processing_time_ms: Optional[int] = None

class StatusResponse(BaseModel):
    status: str
    engines: Dict[str, bool]
    voices: Dict[str, List[str]]
    cache_size: int

# Korean text preprocessing
def preprocess_korean_text(text: str, enable_preprocessing: bool = True) -> List[str]:
    """Korean text preprocessing with KSS and g2pK"""
    if not enable_preprocessing:
        return [text.strip()] if text.strip() else []
    
    try:
        # 1. Sentence splitting with KSS
        if KSS_AVAILABLE:
            sentences = [s.strip() for s in split_sentences(text) if s.strip()]
        else:
            # Fallback: simple sentence splitting
            sentences = [s.strip() for s in text.replace('\n', '. ').split('. ') if s.strip()]
        
        # 2. Text normalization
        normalized_sentences = []
        for sentence in sentences:
            # Basic number normalization (extend as needed)
            normalized = sentence
            
            # Korean-specific normalizations
            normalized = normalized.replace('…', '...')
            normalized = normalized.replace('~', ' ')
            
            # Apply g2pK for pronunciation hints (optional)
            if G2PK_AVAILABLE and len(normalized) < 100:  # Only for shorter sentences
                try:
                    # g2p can help with pronunciation but we keep original for TTS
                    _ = g2p(normalized)  # Just validate
                except:
                    pass  # Keep original if g2p fails
            
            if normalized:
                normalized_sentences.append(normalized)
        
        return normalized_sentences if normalized_sentences else [text]
        
    except Exception as e:
        logger.warning(f"Korean preprocessing failed: {e}, using original text")
        return [text] if text else []

def generate_cache_key(text: str, engine: str, voice: str, speed: float, pitch: float, 
                      style: Optional[str], seed: Optional[int]) -> str:
    """Generate cache key for synthesis request"""
    key_data = f"{text}|{engine}|{voice}|{speed}|{pitch}|{style}|{seed}"
    return hashlib.sha256(key_data.encode('utf-8')).hexdigest()

def run_ffmpeg_loudnorm(src_path: str, dst_path: str, target_lufs: int = -16):
    """Apply FFmpeg loudnorm filter for EBU R128 compliance"""
    try:
        cmd = [
            "ffmpeg", "-y", "-i", src_path,
            "-af", f"loudnorm=I={target_lufs}:LRA=7:TP=-1.5:print_format=json",
            "-ar", "24000", "-ac", "1",
            dst_path
        ]
        
        result = subprocess.run(cmd, capture_output=True, text=True, timeout=60)
        
        if result.returncode != 0:
            raise subprocess.CalledProcessError(result.returncode, cmd, result.stderr)
            
        logger.info(f"Loudnorm applied: {target_lufs} LUFS")
        return True
        
    except Exception as e:
        logger.error(f"FFmpeg loudnorm failed: {e}")
        return False

async def synthesize_melo(text_segments: List[str], voice: str, speed: float, 
                         pitch: float, output_path: str) -> bool:
    """Synthesize using MeloTTS"""
    try:
        temp_files = []
        
        # Create YAML config for MeloTTS
        config = {
            'voice_preset': voice,
            'language': 'ko',
            'sample_rate': 24000,
            'speed': speed,
            'pitch': pitch,
            'normalize_lufs': -16
        }
        
        config_path = output_path + "_config.yaml"
        with open(config_path, 'w', encoding='utf-8') as f:
            import yaml
            yaml.dump(config, f, allow_unicode=True)
        
        # Synthesize each segment
        for i, segment in enumerate(text_segments):
            segment_output = output_path + f"_seg_{i:03d}.wav"
            
            cmd = [
                "python", "melotts_synth.py",
                "--text", segment,
                "--yaml", config_path,
                "--out", segment_output,
                "--cache-dir", str(CACHE_PATH / "melo")
            ]
            
            process = await asyncio.create_subprocess_exec(
                *cmd,
                cwd=Path(__file__).parent,
                stdout=asyncio.subprocess.PIPE,
                stderr=asyncio.subprocess.PIPE
            )
            
            stdout, stderr = await process.communicate()
            
            if process.returncode != 0:
                logger.error(f"MeloTTS segment {i} failed: {stderr.decode()}")
                continue
            
            if Path(segment_output).exists():
                temp_files.append(segment_output)
        
        # Concatenate segments
        if temp_files:
            if len(temp_files) == 1:
                shutil.move(temp_files[0], output_path)
            else:
                concat_cmd = ["ffmpeg", "-y"]
                for tf in temp_files:
                    concat_cmd.extend(["-i", tf])
                
                filter_complex = f"concat=n={len(temp_files)}:v=0:a=1[out]"
                concat_cmd.extend(["-filter_complex", filter_complex, "-map", "[out]", output_path])
                
                result = subprocess.run(concat_cmd, capture_output=True, timeout=120)
                if result.returncode == 0:
                    # Clean up temp files
                    for tf in temp_files:
                        try:
                            os.remove(tf)
                        except:
                            pass
                else:
                    logger.error(f"FFmpeg concat failed: {result.stderr.decode()}")
                    return False
        
        # Clean up config
        try:
            os.remove(config_path)
        except:
            pass
        
        return Path(output_path).exists()
        
    except Exception as e:
        logger.error(f"MeloTTS synthesis failed: {e}")
        return False

async def synthesize_openvoice(text: str, voice: str, speed: float, pitch: float,
                              style: Optional[str], seed: Optional[int], 
                              output_path: str) -> bool:
    """Synthesize using OpenVoice V2"""
    try:
        # OpenVoice synthesis script call
        cmd = [
            "python", "openvoice_synth.py",
            "--voice", voice,
            "--style", style or "neutral",
            "--text", text,
            "--speed", str(speed),
            "--pitch", str(pitch),
            "--out", output_path
        ]
        
        if seed is not None:
            cmd.extend(["--seed", str(seed)])
        
        process = await asyncio.create_subprocess_exec(
            *cmd,
            cwd=Path(__file__).parent,
            stdout=asyncio.subprocess.PIPE,
            stderr=asyncio.subprocess.PIPE
        )
        
        stdout, stderr = await process.communicate()
        
        if process.returncode != 0:
            logger.error(f"OpenVoice synthesis failed: {stderr.decode()}")
            return False
        
        return Path(output_path).exists()
        
    except Exception as e:
        logger.error(f"OpenVoice synthesis error: {e}")
        return False

# API endpoints
@app.get("/", response_model=StatusResponse)
async def get_status():
    """Get service status"""
    voices = {
        "melo": ["ko_standard_f", "ko_standard_m", "ko_expressive_f"],
        "openvoice": ["k-female-a", "k-female-b", "k-male-a", "k-male-b"]
    }
    
    # Check cache size
    cache_size = 0
    try:
        for file in CACHE_PATH.rglob("*.wav"):
            cache_size += file.stat().st_size
        cache_size = cache_size // (1024 * 1024)  # MB
    except:
        cache_size = 0
    
    return StatusResponse(
        status="running",
        engines={"melo": True, "openvoice": True},
        voices=voices,
        cache_size=cache_size
    )

@app.post("/synthesize", response_model=TtsResponse)
async def synthesize_text(request: TtsRequest):
    """Main TTS synthesis endpoint"""
    start_time = time.time()
    
    try:
        # Validate input
        if not request.text.strip():
            raise HTTPException(status_code=400, detail="Empty text")
        
        # Generate cache key
        cache_key = generate_cache_key(
            request.text, request.engine, request.voice, 
            request.speed, request.pitch, request.style, request.seed
        )
        
        # Setup output paths
        session_dir = BASE_PATH / request.session_id
        session_dir.mkdir(parents=True, exist_ok=True)
        
        timestamp = int(time.time() * 1000)
        cache_file = CACHE_PATH / f"{cache_key}.wav"
        raw_output = session_dir / f"{timestamp}_{uuid.uuid4().hex[:6]}_raw.wav"
        final_output = session_dir / f"{timestamp}_{uuid.uuid4().hex[:6]}_{request.engine}_{request.voice}.wav"
        
        # Check cache first
        if cache_file.exists():
            logger.info(f"Cache hit: {cache_key[:8]}")
            shutil.copy2(cache_file, final_output)
        else:
            # Preprocess Korean text
            text_segments = preprocess_korean_text(request.text, request.enable_preprocessing)
            
            if not text_segments:
                raise HTTPException(status_code=400, detail="No valid text segments after preprocessing")
            
            # Synthesize based on engine
            synthesis_success = False
            
            if request.engine == "melo":
                synthesis_success = await synthesize_melo(
                    text_segments, request.voice, request.speed, 
                    request.pitch, str(raw_output)
                )
            elif request.engine == "openvoice":
                synthesis_success = await synthesize_openvoice(
                    request.text, request.voice, request.speed, 
                    request.pitch, request.style, request.seed, str(raw_output)
                )
            else:
                raise HTTPException(status_code=400, detail=f"Unsupported engine: {request.engine}")
            
            if not synthesis_success:
                raise HTTPException(status_code=500, detail="TTS synthesis failed")
            
            # Apply loudness normalization
            if run_ffmpeg_loudnorm(str(raw_output), str(final_output), request.normalize_lufs):
                # Save to cache
                try:
                    shutil.copy2(final_output, cache_file)
                    logger.info(f"Cached: {cache_key[:8]}")
                except Exception as e:
                    logger.warning(f"Cache save failed: {e}")
            else:
                # Use raw output if normalization failed
                shutil.move(raw_output, final_output)
        
        # Clean up raw file
        if raw_output.exists():
            try:
                os.remove(raw_output)
            except:
                pass
        
        # Generate metadata
        processing_time = int((time.time() - start_time) * 1000)
        
        meta = {
            "engine": request.engine,
            "voice": request.voice,
            "language": "ko",
            "speed": request.speed,
            "pitch": request.pitch,
            "style": request.style,
            "seed": request.seed,
            "normalize_lufs": request.normalize_lufs,
            "path": str(final_output),
            "cache_key": cache_key,
            "processing_time_ms": processing_time,
            "segments_count": len(preprocess_korean_text(request.text, request.enable_preprocessing)),
            "enable_preprocessing": request.enable_preprocessing
        }
        
        # Save metadata
        meta_file = final_output.with_suffix('.json')
        with open(meta_file, 'w', encoding='utf-8') as f:
            json.dump(meta, f, ensure_ascii=False, indent=2)
        
        logger.info(f"Synthesis completed: {request.engine}/{request.voice}, {processing_time}ms")
        
        return TtsResponse(
            ok=True,
            path=str(final_output),
            meta=meta,
            processing_time_ms=processing_time
        )
        
    except HTTPException:
        raise
    except Exception as e:
        logger.error(f"Synthesis error: {e}", exc_info=True)
        return TtsResponse(
            ok=False,
            error=str(e),
            processing_time_ms=int((time.time() - start_time) * 1000)
        )

@app.post("/batch_synthesize")
async def batch_synthesize(requests: List[TtsRequest]):
    """Batch synthesis endpoint"""
    results = []
    
    # Use ThreadPoolExecutor for parallel processing
    with ThreadPoolExecutor(max_workers=4) as executor:
        tasks = []
        for req in requests:
            task = asyncio.create_task(synthesize_text(req))
            tasks.append(task)
        
        for task in tasks:
            result = await task
            results.append(result)
    
    return {"results": results}

@app.delete("/cache")
async def clear_cache():
    """Clear TTS cache"""
    try:
        cache_size_before = sum(f.stat().st_size for f in CACHE_PATH.rglob("*.wav")) // (1024*1024)
        
        for file in CACHE_PATH.rglob("*"):
            if file.is_file():
                try:
                    file.unlink()
                except:
                    pass
        
        return {"ok": True, "cleared_mb": cache_size_before}
    except Exception as e:
        return {"ok": False, "error": str(e)}

@app.post("/bgm_mix")
async def mix_with_bgm(
    narration_path: str,
    bgm_path: str,
    output_path: str,
    bgm_volume: float = 0.18,
    ducking_threshold: float = 0.05,
    ducking_ratio: float = 8.0
):
    """Mix narration with background music using sidechain compression"""
    try:
        cmd = [
            "ffmpeg", "-y",
            "-stream_loop", "-1", "-i", bgm_path,
            "-i", narration_path,
            "-filter_complex",
            f"[0:a]volume={bgm_volume}[aBGM];[aBGM][1:a]sidechaincompress=threshold={ducking_threshold}:ratio={ducking_ratio}:attack=50:release=900:makeup=6[mix]",
            "-map", "[mix]",
            "-shortest",
            "-ar", "48000", "-ac", "2",
            output_path
        ]
        
        result = subprocess.run(cmd, capture_output=True, text=True, timeout=180)
        
        if result.returncode == 0:
            return {"ok": True, "path": output_path}
        else:
            return {"ok": False, "error": result.stderr}
            
    except Exception as e:
        return {"ok": False, "error": str(e)}

if __name__ == "__main__":
    import uvicorn
    
    # Create logs directory
    Path("logs").mkdir(exist_ok=True)
    
    logger.info("Starting Korean TTS Microservice")
    logger.info(f"Data path: {BASE_PATH}")
    logger.info(f"KSS available: {KSS_AVAILABLE}")
    logger.info(f"g2pK available: {G2PK_AVAILABLE}")

    host = os.environ.get("TTS_HOST", "0.0.0.0")
    port = int(os.environ.get("TTS_PORT", 8099))

    try:
        uvicorn.run(app, host=host, port=port, log_level="info")
    except OSError as e:
        # Port in use: fall back to ephemeral port to keep CLI/dev flows running
        if getattr(e, "winerror", None) == 10048 or getattr(e, "errno", None) == 98:
            logger.warning(f"Port {port} busy, retrying on ephemeral port 0: {e}")
            uvicorn.run(app, host=host, port=0, log_level="info")
        else:
            raise
