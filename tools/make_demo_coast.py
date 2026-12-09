"""Render a fictional coastline and a seamless inspection orbit for the offline viewer.
Optional build tool: Python, numpy, OpenCV and FFmpeg with libx264. No external media.
"""
from pathlib import Path
import math
import subprocess
import cv2
import numpy as np

rng=np.random.default_rng(492)
N=2048
def noise(n):
    return cv2.resize(rng.normal(0,1,(n,n)).astype("f"),(N,N),interpolation=cv2.INTER_CUBIC)
yy,xx=np.mgrid[0:N,0:N].astype("f")/N
low=noise(8); mid=noise(32); fine=noise(130); micro=noise(550); grain=rng.normal(0,1,(N,N)).astype("f")
def mix(a,b,t): return a+(b-a)*np.clip(t,0,1)[...,None]
def color(r,g,b):return np.array([r,g,b],dtype='f')
shore=.51+.11*np.sin(yy*9+1.0)+.055*np.sin(yy*20+.5)+.025*low+.006*mid+.0018*fine-xx
hill=np.maximum(shore,0)*87+np.clip(shore/.06,0,1)*(9*low+4*mid+1.2*fine)
deep=mix(color(27,63,78),color(32,125,133),np.exp(-np.maximum(-shore,0)*8))
water=mix(deep,color(112,182,165),np.exp(-np.maximum(-shore,0)*49)*.91)
water+=(3.5*low+2*mid+1.5*fine+.8*micro)[...,None]
# Underwater shelves, broken wave fronts and waterline.
shelf=np.exp(-abs(shore+.065+mid*.012)*38)*np.clip(.50+.25*mid+.16*fine,0,1)
water=mix(water,color(49,111,108),shelf*.62)
phase=shore*265+mid*.6+fine*.095
foam=np.maximum(0,np.cos(phase))**14*np.exp(-np.maximum(0,-shore)*29)*np.clip(.63+.23*micro+.10*grain,0,1)
water=mix(water,color(220,233,220),foam*.89)
water+=((np.cos(yy*3200+xx*640+fine*3)*1.7+grain*.7)*np.clip(-shore*15,0,1))[...,None]
sand=mix(color(168,145,103),color(226,207,159),np.clip(shore*92,0,1))
sand+=(2.9*mid+1.4*fine+1.9*grain)[...,None]
land=mix(color(109,120,72),color(160,151,86),np.clip(.40+.25*mid+.25*low,0,1))
land+=(5.2*fine+3.8*micro+2.7*grain)[...,None]
green=np.clip((shore-.026-.009*mid-.005*low)*44,0,1)
terrain=mix(sand,land,green)
rock=np.clip((mid*.5+low*.63+fine*.22-.48)*3,0,1)*np.clip(1-abs(shore-.014)*13,0,1)
slate=mix(color(67,76,72),color(168,157,125),np.clip(.55+.24*fine+.20*micro+.07*grain,0,1))
terrain=mix(terrain,slate,rock)
img=np.ascontiguousarray(np.clip(mix(water,terrain,np.clip((shore+.001)*1050,0,1)),0,255).astype('uint8'))
# Low coastal scrub and their cast shadows, with varied crown sizes.
trees=[]
for i in range(165000):
    x,y=rng.integers(3,N-4,2)
    if green[y,x]<.86 or low[y,x]+.74*mid[y,x]+fine[y,x]*.27 < -.58:continue
    radius=float(rng.uniform(1.2,5.2)); shade=float(rng.uniform(-10,12))+float(low[y,x])*5
    trees.append((x,y,radius,shade))
for x,y,r,k in trees:
    cv2.ellipse(img,(int(x+r*.72),int(y+r*.54)),(max(1,int(r*1.14)),max(1,int(r*.66))),28,0,360,(58,68,46),-1,cv2.LINE_AA)
for x,y,r,k in trees:
    c=(int(68+k),int(86+k),int(52+k*.8))
    cv2.circle(img,(int(x),int(y)),max(1,int(r)),c,-1,cv2.LINE_AA)
    cv2.ellipse(img,(int(x-r*.25),int(y-r*.25)),(max(1,int(r*.73)),max(1,int(r*.45))),-38,0,360,(int(92+k),int(105+k),int(63+k*.8)),-1,cv2.LINE_AA)
W,H=960,540
Y,X=np.mgrid[:H,:W].astype('f');X=(X+.5-W/2)/(W*.77);Y=(Y+.5-H/2)/(W*.77)
dest=Path(__file__).resolve().parents[1]/'app/src/main/res/raw/coast_demo.mp4'
dest.parent.mkdir(exist_ok=True)
cmd=['ffmpeg','-hide_banner','-loglevel','error','-y','-f','rawvideo','-pixel_format','rgb24','-video_size',f'{W}x{H}','-framerate','24','-i','-','-an','-c:v','libx264','-preset','medium','-crf','23','-pix_fmt','yuv420p','-movflags','+faststart',str(dest)]
with subprocess.Popen(cmd,stdin=subprocess.PIPE) as pipe:
    for i in range(288):
        t=i*math.tau/288; yaw=.38+.032*math.sin(t); pitch=.29+.012*math.cos(t)
        dx=X*math.cos(yaw)-(Y*math.cos(pitch)-math.sin(pitch))*math.sin(yaw)
        dy=X*math.sin(yaw)+(Y*math.cos(pitch)-math.sin(pitch))*math.cos(yaw)
        dz=math.cos(pitch)+Y*math.sin(pitch);cx=992+37*math.cos(t);cy=1090+46*math.sin(t)
        z=np.zeros_like(X)
        for _ in range(3):
            d=(830-z)/dz; u=cx+d*dx; v=cy+d*dy
            z=cv2.remap(hill,u,v,cv2.INTER_LINEAR,borderMode=cv2.BORDER_REPLICATE)
        frame=cv2.remap(img,u,v,cv2.INTER_LINEAR,borderMode=cv2.BORDER_REPLICATE)
        pipe.stdin.write(frame.tobytes())
    pipe.stdin.close()
    if pipe.wait():raise RuntimeError("FFmpeg failed")
