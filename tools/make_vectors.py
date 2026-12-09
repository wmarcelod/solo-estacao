"""Regenerate independent fixtures with pymavlink==2.4.49 (developer dependency only)."""
from pathlib import Path
from pymavlink.dialects.v10 import ardupilotmega as v1
from pymavlink.dialects.v20 import ardupilotmega as v2

out = {}
for name, lib in (("v1", v1), ("v2", v2)):
    m = lib.MAVLink(None, srcSystem=7, srcComponent=1)
    m.seq = 19
    def put(k, msg): out[name+"."+k] = msg.pack(m).hex()
    put("hb", m.heartbeat_encode(2, 3, 129, 5, 4))
    put("standby", m.heartbeat_encode(2, 3, 1, 4, 3))
    put("armed", m.heartbeat_encode(2, 3, 129, 4, 4))
    put("rtl", m.heartbeat_encode(2, 3, 129, 6, 4))
    put("gcs", m.heartbeat_encode(6, 8, 0, 0, 0))
    put("gps", m.gps_raw_int_encode(0, 3, 0, 0, 0, 0, 0, 0, 0, 15))
    put("pos", m.global_position_int_encode(999, -220000000, -480000000, 900000, 12340, 300, 400, 0, 4250))
    put("home", m.home_position_encode(-220001000,-480001000,900000,0,0,0,[1,0,0,0],0,0,0))
    put("ground", m.global_position_int_encode(999, 10, 20, 900000, 0, 0, 0, 0, 4250))
    put("power", m.sys_status_encode(0, 0, 0, 100, 15700, 400, 87, 0, 0, 0, 0, 0, 0))
    put("unknownPower", m.sys_status_encode(0, 0, 0, 100, 65535, -1, -1, 0, 0, 0, 0, 0, 0))
    put("ok", m.command_ack_encode(400, 0))
    put("refused", m.command_ack_encode(400, 2))
    gm=lib.MAVLink(None,srcSystem=7,srcComponent=154)
    for k,msg in (("camVideo",gm.gopro_heartbeat_encode(2,0,0)),("camPhoto",gm.gopro_heartbeat_encode(2,1,0)),
                  ("camRec",gm.gopro_heartbeat_encode(2,0,1)),("camOff",gm.gopro_heartbeat_encode(0,0,0)),
                  ("camModeOK",gm.gopro_set_response_encode(1,0)),("camOK",gm.gopro_set_response_encode(2,0)),
                  ("camReject",gm.gopro_set_response_encode(2,1))):
        out[name+"."+k]=msg.pack(gm).hex()
    if name == "v2":
        put("otherAck", m.command_ack_encode(400, 2, 0, 0, 254, 190))
        m.signing.secret_key=bytes(range(32))
        m.signing.sign_outgoing=True
        put("signed", m.heartbeat_encode(2, 3, 129, 5, 4))
m = v1.MAVLink(None, srcSystem=255, srcComponent=190)
for k,mode in (("HOLD",5),("RTL",6),("LAND",9),("GUIDED",4)):
    out[k]=m.set_mode_encode(7,1,mode).pack(m).hex()
for k,cmd,arm,alt in (("ARM",400,1,0),("TAKEOFF",22,0,3)):
    out[k]=m.command_long_encode(7,1,cmd,0,arm,0,0,0,0,0,alt).pack(m).hex()
for k,cmd,val in (("toPhoto",1,1),("toVideo",1,0),("shutter",2,1),("stop",2,0)):
    out[k]=m.gopro_set_request_encode(7,154,cmd,[val,0,0,0]).pack(m).hex()
folder=Path(__file__).resolve().parents[1]/"app/src/test/resources"
folder.mkdir(parents=True,exist_ok=True)
(folder/"wire.properties").write_text("".join(f"{k}={v}\n" for k,v in out.items()), encoding="ascii")

