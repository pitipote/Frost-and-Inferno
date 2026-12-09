from pathlib import Path
import math,random,subprocess,wave,struct,tempfile
out=Path("src/main/resources/assets/stone_sentinel/sounds/sovereign");out.mkdir(parents=True,exist_ok=True)
sr=24000; rng=random.Random(741)
spec={"awaken":(3.2,45,79),"charge":(3.2,75,330),"lock":(.42,410,220),"beam":(1.5,145,48),"capture":(1.8,180,520),"throw":(.95,190,42),"fracture":(2.2,80,40),"impact":(.85,85,32),"tell":(.48,95,160)}
for name,(duration,start,end) in spec.items():
 samples=[];phase=0;noise=0
 for i in range(int(sr*duration)):
  t=i/sr;u=t/duration;freq=start+(end-start)*u;phase+=2*math.pi*freq/sr
  noise=.91*noise+.09*rng.uniform(-1,1)
  env=min(1,t/.045)*min(1,(duration-t)/.12)
  if name in ("impact","beam","throw","fracture"):env*=math.exp(-2.2*u)
  if name=="charge":env*=.2+.8*u
  wobble=1+.10*math.sin(2*math.pi*3*t)
  sig=(.42*math.sin(phase)+.17*math.sin(phase*1.51)+.12*math.sin(phase*2.003)+.18*noise)*env*wobble
  if name=="beam":sig+=.12*math.sin(phase*4.1)*env
  samples.append(int(32767*max(-.92,min(.92,sig))))
 with tempfile.TemporaryDirectory() as d:
  file=Path(d)/"sound.wav"
  with wave.open(str(file),"wb") as w:w.setparams((1,2,sr,0,"NONE","not compressed"));w.writeframes(struct.pack("<%dh"%len(samples),*samples))
  subprocess.run(["ffmpeg","-v","error","-y","-i",str(file),"-c:a","libvorbis","-q:a","4",str(out/(name+".ogg"))],check=True)
