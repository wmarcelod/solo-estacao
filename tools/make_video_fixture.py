"""Generate a short synthetic H.264 / RTP clip for Android decoder tests (requires FFmpeg)."""
import socket
import struct
import subprocess
import tempfile
from pathlib import Path

out=Path(__file__).resolve().parents[1]/"app/src/androidTest/assets/test-pattern.rtp"
out.parent.mkdir(parents=True,exist_ok=True)
with socket.socket(socket.AF_INET,socket.SOCK_DGRAM) as sock, tempfile.TemporaryDirectory() as tmp:
    sock.bind(("127.0.0.1",0))
    sock.setsockopt(socket.SOL_SOCKET,socket.SO_RCVBUF,1024*1024)
    port=sock.getsockname()[1]
    command=["ffmpeg","-hide_banner","-loglevel","error","-re","-f","lavfi","-i",
             "testsrc2=size=1280x720:rate=10","-frames:v","8","-c:v","libx264","-pix_fmt",
             "yuv420p","-tune","zerolatency","-b:v","500k","-x264-params",
             "repeat-headers=1:keyint=4","-f","rtp","-payload_type","96","-sdp_file",
             str(Path(tmp)/"sample.sdp"),f"rtp://127.0.0.1:{port}?pkt_size=1000"]
    with subprocess.Popen(command) as process, out.open("wb") as f:
        sock.settimeout(.3)
        while True:
            try: p,_=sock.recvfrom(2048)
            except socket.timeout:
                if process.poll() is not None: break
                continue
            f.write(struct.pack(">H",len(p))+p)
        if process.returncode or not f.tell(): raise SystemExit("No valid test clip")

