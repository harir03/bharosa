import numpy as np, wave
SR=44100; D=54.5; N=int(SR*D)
L=np.zeros(N); R=np.zeros(N); rs=np.random.default_rng(7)
def mn(m): return 440*2**((m-69)/12)
def add(at,sig,pan=0.5):
    i0=int(at*SR); i1=min(N,i0+len(sig)); sig=sig[:i1-i0]; L[i0:i1]+=sig*(1-pan); R[i0:i1]+=sig*pan
# retro 0-5.6 (same as before)
n=int(4.0*SR); tt=np.arange(n)/SR
nz=rs.standard_normal(n); rat=(0.5+0.5*np.sign(np.sin(2*np.pi*24*tt)))*nz*0.05
hum=np.sin(2*np.pi*50*tt)*0.02+np.sin(2*np.pi*100*tt)*0.01
add(0,(rat+hum)*np.minimum(1,tt/0.1))
for at in [0.0,0.5]:
    k=np.arange(int(0.08*SR))/SR; add(at,np.sin(2*np.pi*1000*k)*0.12*np.exp(-k*20))
for i,m in enumerate([72,76,79,76,74,77,81,77]):
    at=1.0+i*0.375; k=np.arange(int(0.6*SR))/SR
    add(at,(np.sin(2*np.pi*mn(m)*k)+0.3*np.sin(2*np.pi*3*mn(m)*k))*np.exp(-k*5)*0.05)
for i in range(16): k=np.arange(int(0.02*SR))/SR; add(2.7+i*0.062,rs.standard_normal(len(k))*np.exp(-k*200)*0.06)
k=np.arange(int(1.6*SR))/SR
for m in [60,64,67,72,76]: add(4.0,np.sin(2*np.pi*mn(m)*k)*np.minimum(1,k/0.05)*np.exp(-k*1.2)*0.03, 0.3+0.1*(m%5))
sw=int(0.5*SR); kk=np.arange(sw)/SR; add(3.5,rs.standard_normal(sw)*0.05*(kk/0.5)**2)
def piano(at,m,v=0.06,d=2.0,pan=0.5):
    tt=np.arange(int(d*SR))/SR; f=mn(m)
    s=(np.sin(2*np.pi*f*tt)+0.5*np.sin(2*np.pi*2*f*tt)*np.exp(-tt*3)+0.25*np.sin(2*np.pi*3*f*tt)*np.exp(-tt*5))*np.exp(-tt*2.2)*np.minimum(1,tt/0.004)
    add(at,s*v,pan)
# hook 5.6-10.8: drone, piano on words, clock ticks
k=np.arange(int(5.4*SR))/SR
add(5.6,(np.sin(2*np.pi*mn(33)*k)+0.4*np.sin(2*np.pi*mn(40)*k))*np.minimum(1,k/0.6)*np.clip((5.4-k)/0.3,0,1)*0.06)
for at,m in [(5.7,69),(5.92,72),(6.36,76),(6.58,74)]: piano(at,m,0.07)
x=7.4
while x<10.6:
    kk=np.arange(int(0.03*SR))/SR; add(x,np.sin(2*np.pi*3200*kk)*np.exp(-kk*180)*0.05,0.6); x+=0.6
for at,m in [(9.25,64),(9.37,67),(9.49,71)]: piano(at,m,0.06)
sw=int(1.0*SR); kk=np.arange(sw)/SR; add(9.8,rs.standard_normal(sw)*0.07*(kk/1.0)**3)
# main from 10.8, 100 bpm
B=0.6; H=10.8
prog=[[45,52,60,64,67],[41,48,57,60,64],[48,55,64,67,71],[43,50,59,62,67]]
def soft(x): return 41.4<=x<44.4
x=H; i=0
while x<D-1.2:
    ch=prog[i%4]; dur=4*B+1.0; tt=np.arange(int(dur*SR))/SR; env=np.minimum(1,tt/0.3)*np.clip((dur-tt)/1.0,0,1)
    for j,m in enumerate(ch):
        f=mn(m); add(x,(np.sin(2*np.pi*f*tt)+0.3*np.sin(2*np.pi*f*1.003*tt+1))*env*0.028,0.2+0.6*j/4)
    if not soft(x):
        tt2=np.arange(int(4*B*SR))/SR; add(x,np.sin(2*np.pi*mn(ch[0]-12)*tt2)*np.exp(-tt2*0.7)*0.11)
    x+=4*B; i+=1
def chord_at(x): return prog[int((x-H)//(4*B))%4]
x=H; n=0; idx=[0,2,3,4,3,2,4,3]
while x<D-2.5:
    if not soft(x) and x>=13.2:
        m=chord_at(x)[idx[n%8]]+12; tt=np.arange(int(0.6*SR))/SR
        add(x,(np.sin(2*np.pi*mn(m)*tt)+0.2*np.sin(2*np.pi*2*mn(m)*tt))*np.exp(-tt*7)*np.minimum(1,tt/0.004)*0.03,0.5+0.3*np.sin(n*0.7))
    n+=1; x+=B/2
def kick(at,v):
    tt=np.arange(int(0.35*SR))/SR; f=45+85*np.exp(-tt*32); add(at,np.sin(2*np.pi*np.cumsum(f)/SR)*np.exp(-tt*9)*v)
def hat(at,v=0.04):
    tt=np.arange(int(0.05*SR))/SR; z=np.diff(np.concatenate([[0],rs.standard_normal(len(tt))])); add(at,z*np.exp(-tt*80)*v,0.62)
x=H
while x<D-3:
    if not soft(x):
        kick(x,0.28)
        if x>=13.2: hat(x+B/2); hat(x+B/4,0.02); hat(x+3*B/4,0.02)
    x+=B
def impact(at,v=0.5):
    tt=np.arange(int(1.6*SR))/SR; f=36+60*np.exp(-tt*12); add(at,np.sin(2*np.pi*np.cumsum(f)/SR)*np.exp(-tt*2.5)*v)
    sw=int(0.5*SR); kk=np.arange(sw)/SR; add(at-0.5,rs.standard_normal(sw)*0.04*(kk/0.5)**2)
for at in [10.8,21.6,44.4,49.8]: impact(at)
for at in [24.6,34.2,41.4]: impact(at,0.25)
def blip(at,f,dur=0.12,vol=0.10,f2=None):
    n_=int(dur*SR); tt=np.arange(n_)/SR; ff=np.full(n_,f) if f2 is None else np.linspace(f,f2,n_)
    add(at,np.sin(2*np.pi*np.cumsum(ff)/SR)*np.exp(-tt*3/dur)*np.minimum(1,tt/0.003)*vol)
def whoosh(at,d=0.5,v=0.05):
    n_=int(d*SR); kk=np.arange(n_)/SR; z=rs.standard_normal(n_); z=np.convolve(z,np.ones(30)/30,'same'); add(at,z*np.sin(np.pi*kk/d)**2*v*3)
# side key + listening chime
blip(11.5,mn(76),0.3,0.06); blip(11.6,mn(83),0.4,0.05)
# check ticks
for i in range(5): blip(16.2+0.4+i*0.42,mn(88) if i<4 else mn(72),0.12,0.05)
# toggle click + whoosh in
whoosh(19.2,0.9,0.05); blip(20.45,1800,0.04,0.12,900); blip(20.5,mn(84),0.5,0.05)
# fixed chord
for d,m in [(0,76),(0.09,79),(0.18,84)]: blip(21.7+d,mn(m),1.0,0.06)
# plan q&a
blip(28.95,mn(81),0.25,0.05,mn(76)); blip(29.6,mn(76),0.25,0.05,mn(81))
# cards
whoosh(30.7,0.6,0.06); whoosh(30.95,0.6,0.06); blip(31.4,1500,0.05,0.08,900); blip(31.65,1500,0.05,0.08,900)
# yes macro
whoosh(39.0,0.8,0.05)
# close resolve
for d,m in [(0,69),(0.12,76),(0.24,81),(0.36,84)]: piano(50.0+d,m,0.06,3.5)
t=np.arange(N)/SR; fade=np.minimum(1,t/0.05)*np.clip((D-t)/2.0,0,1)
out=np.stack([L*fade,R*fade],1); out/=np.abs(out).max(); out*=0.7
w=wave.open('music3.wav','wb'); w.setnchannels(2); w.setsampwidth(2); w.setframerate(SR); w.writeframes((out*32767).astype('<i2').tobytes()); w.close(); print('ok')
