"""Bring up a private ArduCopter SITL for the optional PhoneSitlTest.

Linux / WSL: python3 tools/phone_sitl.py /path/to/arducopter /path/to/copter.parm
The USB reverse port and remaining steps are in docs/simulador.md.
"""
import pathlib
import selectors
import socket
import struct
import subprocess
import sys
import tempfile
import time

HOST = "127.0.0.1"
PORT = 39861

def run(binary, params):
    with tempfile.TemporaryDirectory(prefix="solo-usb-") as home, socket.socket() as server, socket.socket(socket.AF_INET, socket.SOCK_DGRAM) as radio:
        server.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
        server.bind((HOST, PORT))
        server.listen(1)
        server.settimeout(180)
        radio.bind((HOST, 0))
        par = pathlib.Path(home) / "bench.parm"
        par.write_text(params.read_text() + "\nMAV1_EXT_STAT 4\nMAV1_POSITION 5\nSR0_EXT_STAT 4\nSR0_POSITION 5\nSERIAL0_PROTOCOL 1\n")
        print("Aguardando o teste do Android pelo USB", flush=True)
        conn, _ = server.accept()
        with conn, open(pathlib.Path(home)/"sitl.log", "w") as log:
            proc = subprocess.Popen([str(binary), "-M","quad","--defaults",str(par),"--sim-address",HOST,
                "--base-port","35790","--serial0",f"udpclient:{HOST}:{radio.getsockname()[1]}",
                "--serial1","none","--serial2","none"], cwd=home, stdout=log, stderr=log)
            try:
                with selectors.DefaultSelector() as sel:
                    sel.register(conn,selectors.EVENT_READ)
                    sel.register(radio,selectors.EVENT_READ)
                    pending=bytearray()
                    peer=None
                    finish=time.monotonic()+240
                    while time.monotonic()<finish and proc.poll() is None:
                        for k,_ in sel.select(.5):
                            if k.fileobj is radio:
                                data, origin=radio.recvfrom(65507)
                                if origin[0]!=HOST or (peer and origin!=peer): continue
                                peer=origin
                                conn.sendall(struct.pack(">H",len(data))+data)
                            else:
                                data=conn.recv(65536)
                                if not data: return
                                pending.extend(data)
                                while len(pending)>=2:
                                    n=int.from_bytes(pending[:2],"big")
                                    if not 0<n<=65507: raise ValueError("invalid datagram")
                                    if len(pending)<n+2: break
                                    if peer: radio.sendto(pending[2:2+n],peer)
                                    del pending[:2+n]
                    raise RuntimeError("Simulador interrompido ou tempo esgotado")
            finally:
                proc.terminate()
                try: proc.wait(5)
                except subprocess.TimeoutExpired: proc.kill();proc.wait()
if __name__=="__main__":
    run(pathlib.Path(sys.argv[1]).resolve(strict=True),pathlib.Path(sys.argv[2]).resolve(strict=True))
