@echo off
REM Korean TTS Microservice Startup Script for Windows
REM MeloTTS + OpenVoice V2 FastAPI Service

echo Starting Korean TTS Microservice...
echo ==================================

REM Check if Python is available
python --version >nul 2>&1
if %errorlevel% neq 0 (
    echo ERROR: Python not found. Please install Python 3.10+ and add to PATH.
    pause
    exit /b 1
)

REM Check if FFmpeg is available
ffmpeg -version >nul 2>&1
if %errorlevel% neq 0 (
    echo WARNING: FFmpeg not found. Audio processing may fail.
    echo Please install FFmpeg and add to PATH for full functionality.
    echo.
)

REM Set environment variables
set TTS_DATA_PATH=%~dp0..\..\data\tts
set TTS_PORT=8099

REM Create necessary directories
if not exist "%TTS_DATA_PATH%" mkdir "%TTS_DATA_PATH%"
if not exist "logs" mkdir "logs"

REM Install dependencies if requirements file is newer
if exist "requirements_new.txt" (
    echo Installing/updating dependencies...
    python -m pip install --upgrade pip
    python -m pip install -r requirements_new.txt
    if %errorlevel% neq 0 (
        echo ERROR: Failed to install dependencies.
        echo Please check requirements_new.txt and internet connection.
        pause
        exit /b 1
    )
)

echo.
echo TTS Service Configuration:
echo - Data Path: %TTS_DATA_PATH%
echo - Port: %TTS_PORT%
echo - Korean preprocessing: KSS + g2pK
echo - Engines: MeloTTS (MIT) + OpenVoice V2 (MIT)
echo - Audio: 24kHz mono, -16 LUFS loudnorm
echo.

REM Start the TTS service
echo Starting FastAPI TTS service...
python app_tts.py

REM If we get here, the service stopped
echo.
echo TTS service stopped.
pause