from pathlib import Path
import math, random, struct, wave, tempfile, subprocess
out=Path("src/main/resources/assets/veiled_oracle/sounds");out.mkdir(parents=True,exist_ok=True)
sr=24000
def encode(wav, target):
 subprocess.run(["ffmpeg","-v","error","-y","-i",str(wav),"-ac","1","-c:a","libvorbis","-q:a","4",str(target)],check=True)
with tempfile.TemporaryDirectory() as d:
 d=Path(d)
 for name,dur,lo,hi in [("gaze",2.0,170,290),("curse",1.3,260,90),("wave",.9,100,45)]:
  rng=random.Random(741);phase=0;noise=0;data=[]
  for i in range(int(sr*dur)):
   t=i/sr;u=t/dur;phase+=2*math.pi*(lo+(hi-lo)*u)/sr;noise=.9*noise+.1*rng.uniform(-1,1)
   env=min(1,t/.09)*min(1,(dur-t)/.16)
   val=(.28*math.sin(phase)+.13*math.sin(phase*1.5)+.1*math.sin(phase*2)+.07*noise)*env
   data.append(int(val*32767))
  wav=d/(name+".wav")
  with wave.open(str(wav),"wb") as w:w.setparams((1,2,sr,0,"NONE","not compressed"));w.writeframes(struct.pack("<%dh"%len(data),*data))
  encode(wav,out/(name+".ogg"))
 lines=[
 ("start","Exercice facultatif de relaxation. Vous pouvez arrêter à tout moment."),
 ("notice","Si vous le souhaitez, observez un point confortable, ou regardez ailleurs."),
 ("breathe","Respirez naturellement, sans modifier votre rythme. Relâchez vos épaules si cela vous convient."),
 ("imagine","Imaginez un lieu tranquille. Vous pouvez simplement remarquer les détails qui vous plaisent."),
 ("rest","Prenez ce moment de calme comme vous le souhaitez. Vous restez libre de bouger et de vous arrêter."),
 ("return","Revenez à votre environnement. Bougez vos mains, regardez autour de vous. Fin de l'exercice.")
 ]
 for name,line in lines:
  wav=d/(name+".wav")
  subprocess.run(["espeak-ng","-v","fr-fr","-s","135","-a","65","-w",str(wav),line],check=True)
  encode(wav,out/("guide_"+name+".ogg"))
