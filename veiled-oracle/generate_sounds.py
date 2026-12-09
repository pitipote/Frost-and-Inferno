"""Original, non-vocal fantasy game sound effects, with soft envelopes and room tails."""
from pathlib import Path
import math, random, struct, wave, tempfile, subprocess
out=Path("src/main/resources/assets/veiled_oracle/sounds")
out.mkdir(parents=True,exist_ok=True)
for old in out.glob("guide_*.ogg"):old.unlink()
sr=32000
tau=math.tau
def bell(buf,at,f,amp,decay=1.0,bright=.35):
 start=int(at*sr)
 for i in range(max(0,start),len(buf)):
  t=(i-start)/sr
  if t>decay*5:break
  env=min(1,t/.018)*math.exp(-t/decay)
  v=math.sin(tau*f*t)+bright*math.exp(-t/.23)*math.sin(tau*f*2.71*t)+.18*math.exp(-t/.5)*math.sin(tau*f*1.50*t)
  buf[i]+=amp*env*v
def air(buf,at,dur,lo,hi,amp,seed):
 rng=random.Random(seed);smooth=0;phase=0
 for n in range(int(dur*sr)):
  i=int(at*sr)+n
  if i>=len(buf):break
  t=n/sr;u=t/dur
  env=math.sin(math.pi*u)**1.5
  smooth=.87*smooth+.13*rng.uniform(-1,1)
  phase+=tau*(lo+(hi-lo)*u)/sr
  buf[i]+=amp*env*(.60*smooth+.55*math.sin(phase)+.17*math.sin(phase*1.5))
def make(name,duration,notes,swells):
 b=[0.0]*int(sr*duration)
 for n in notes:bell(b,*n)
 for n in swells:air(b,*n)
 dry=b[:]
 for delay,amp in [(0.081,.13),(.157,.09),(.269,.075),(.411,.045)]:
  k=int(sr*delay)
  for i in range(k,len(b)):b[i]+=dry[i-k]*amp
 peak=max(1e-6,max(map(abs,b)));gain=min(1,.68/peak)
 pcm=[]
 for i,v in enumerate(b):
  t=i/sr;fade=min(1,t/.035,(duration-t)/.18)
  pcm.append(int(32767*max(-.8,min(.8,v*gain*fade))))
 with tempfile.TemporaryDirectory() as td:
  wav=Path(td)/"audio.wav"
  with wave.open(str(wav),"wb") as w:
   w.setparams((1,2,sr,0,"NONE","not compressed"))
   w.writeframes(struct.pack("<%dh"%len(pcm),*pcm))
  subprocess.run(["ffmpeg","-v","error","-y","-i",str(wav),"-c:a","libvorbis","-q:a","5",str(out/(name+".ogg"))],check=True)
make("ambient",3.4,[(0,392,.12,1.1,.2),(.46,587.33,.08,.8,.2)],[(0,2.4,165,196,.055,1)])
make("gaze",2.9,[(0,293.66,.19,.85,.25),(.43,440,.14,.9,.26),(1.05,659.25,.12,.65,.3)],[(0,1.8,130,260,.10,2)])
make("daze",1.3,[(0,493.88,.18,.40,.4),(.19,739.99,.13,.3,.28)],[])
make("curse",2.4,[(0,587.33,.22,.85,.42),(.1,392,.17,1.1,.3),(.28,196,.14,.7,.2)],[(0,1.15,285,100,.14,3)])
make("wave",1.65,[(.12,146.83,.24,.46,.3)],[(0,1.2,410,58,.32,4)])
make("strike",.95,[(0,349.23,.17,.22,.45)],[(0,.62,480,130,.26,5)])
make("tether",1.55,[(0,220,.15,.55,.3),(.28,329.63,.1,.4,.32)],[(0,.85,360,170,.15,6)])
make("opening",1.65,[(0,440,.17,.65,.3),(.18,659.25,.12,.45,.25)],[])
make("release",2.7,[(0,293.66,.19,.8,.25),(.17,440,.17,.9,.28),(.42,587.33,.14,.85,.22),(.64,880,.09,.65,.18)],[(0,1.45,120,240,.055,7)])
