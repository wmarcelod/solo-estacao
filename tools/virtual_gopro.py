"""Test-only Solo gimbal. Encodes real MAVLink packets using pymavlink, independently of Android."""
import time
from pymavlink.dialects.v10 import ardupilotmega as mav

class VirtualGoPro:
    def __init__(self):
        self.wire = mav.MAVLink(None, srcSystem=1, srcComponent=mav.MAV_COMP_ID_GIMBAL)
        self.parser = mav.MAVLink(None)
        self.mode = mav.GOPRO_CAPTURE_MODE_VIDEO
        self.recording = False
        self.photos = 0
        self.last = 0

    def encode(self, message):
        data = message.pack(self.wire)
        self.wire.seq = (self.wire.seq + 1) % 256
        return data

    def heartbeat(self):
        self.last = time.monotonic()
        return self.encode(self.wire.gopro_heartbeat_encode(
            mav.GOPRO_HEARTBEAT_STATUS_CONNECTED, self.mode,
            mav.GOPRO_FLAG_RECORDING if self.recording else 0))

    def handle(self, packet):
        if len(packet) < 8 or packet[0] != 0xfe or packet[5] != mav.MAVLINK_MSG_ID_GOPRO_SET_REQUEST:
            return None
        msg = self.parser.decode(bytearray(packet))
        if msg.target_system != 1 or msg.target_component != mav.MAV_COMP_ID_GIMBAL:
            raise AssertionError("Unexpected camera destination")
        value = msg.value[0]
        if msg.cmd_id == mav.GOPRO_COMMAND_CAPTURE_MODE and value in (0, 1) and not self.recording:
            self.mode = value
            event = "photo mode" if value else "video mode"
        elif msg.cmd_id == mav.GOPRO_COMMAND_SHUTTER and self.mode == mav.GOPRO_CAPTURE_MODE_PHOTO and value == 1:
            self.photos += 1
            event = f"photo #{self.photos}"
        elif msg.cmd_id == mav.GOPRO_COMMAND_SHUTTER and self.mode == mav.GOPRO_CAPTURE_MODE_VIDEO and value in (0, 1) and bool(value) != self.recording:
            self.recording = bool(value)
            event = "recording started" if self.recording else "recording stopped"
        else:
            raise AssertionError(f"Unexpected or duplicate command {msg.cmd_id}/{value}")
        print(f"GoPro | {event}", flush=True)
        return [self.encode(self.wire.gopro_set_response_encode(msg.cmd_id, mav.GOPRO_REQUEST_SUCCESS)), self.heartbeat()]
