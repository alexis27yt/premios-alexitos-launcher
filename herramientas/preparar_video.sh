#!/usr/bin/env bash
# Deja un video listo para la pantalla del teatro: 1280×720 (con barras si no es 16:9), 30 fps, H.264 + AAC,
# un cuadro clave cada 2 s (para entrar rápido a media reproducción).
# Uso: herramientas/preparar_video.sh entrada.mp4 salida/<id>.mp4      (id: resumen, bloopers, alexis, trailer)
set -euo pipefail
ffmpeg -hide_banner -y -i "$1" \
  -vf "scale=1280:720:force_original_aspect_ratio=decrease,pad=1280:720:(ow-iw)/2:(oh-ih)/2:black,fps=30,format=yuv420p" \
  -c:v libx264 -preset slow -crf 22 -maxrate 4M -bufsize 8M -g 60 -keyint_min 60 -sc_threshold 0 \
  -c:a aac -b:a 160k -ac 2 -ar 48000 -movflags +faststart "$2"
ffprobe -v error -show_entries format=duration -of default=nw=1:nk=1 "$2" | awk '{printf "Duración: %d s (ponla en config: gala.videos.<id>)\n", $1+0.5}'
