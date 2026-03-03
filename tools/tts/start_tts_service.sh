#!/bin/bash
# Korean TTS Microservice Startup Script for Linux/Mac
# MeloTTS + OpenVoice V2 FastAPI Service

echo "Starting Korean TTS Microservice..."
echo "=================================="

# Check if Python is available
if ! command -v python3 &> /dev/null; then
    echo "ERROR: Python3 not found. Please install Python 3.10+ and add to PATH."
    exit 1
fi

# Check if FFmpeg is available
if ! command -v ffmpeg &> /dev/null; then
    echo "WARNING: FFmpeg not found. Audio processing may fail."
    echo "Please install FFmpeg for full functionality."
    echo ""
fi

# Set environment variables
export TTS_DATA_PATH="$(cd "$(dirname "$0")/../.." && pwd)/data/tts"
export TTS_PORT=8099

# Create necessary directories
mkdir -p "$TTS_DATA_PATH"
mkdir -p "logs"

# Install dependencies if requirements file exists
if [ -f "requirements_new.txt" ]; then
    echo "Installing/updating dependencies..."
    python3 -m pip install --upgrade pip
    python3 -m pip install -r requirements_new.txt
    if [ $? -ne 0 ]; then
        echo "ERROR: Failed to install dependencies."
        echo "Please check requirements_new.txt and internet connection."
        exit 1
    fi
fi

echo ""
echo "TTS Service Configuration:"
echo "- Data Path: $TTS_DATA_PATH"
echo "- Port: $TTS_PORT"
echo "- Korean preprocessing: KSS + g2pK"
echo "- Engines: MeloTTS (MIT) + OpenVoice V2 (MIT)"
echo "- Audio: 24kHz mono, -16 LUFS loudnorm"
echo ""

# Start the TTS service
echo "Starting FastAPI TTS service..."
python3 app_tts.py

# If we get here, the service stopped
echo ""
echo "TTS service stopped."