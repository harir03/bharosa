import numpy as np, wave
SR=44100; D=54.5; N=int(SR*D)
L=np.zeros(N); R=np.zeros(N); rs=np.random.default_rng(5)
def mn(m): return 440*2**((m-69)/12)
def add(at,sig,pan=0.5):
    i0=int(at*SR); i1=min(N,i0+len(sig)); sig=sig[:i1-i0]; L[i0:i1]+=sig*(1-pan); R[i0:i1]+=sig*pan
SEGS=[[9.0,11.5,0,1],[11.5,26.0,20,1.5],[26.0,40.5,44,1.6],[40.5,45.0,69,1.4],[45.0,49.5,77,1.6],[49.5,99,85.3,1]]
def v_of(T):
    for a,b,T0,sp in SEGS:
        v=a+(T-T0)/sp
        if a<=v<b: return v
    return None
# --- retro 0-4.0: projector rattle + hum
n=int(4.0*SR); tt=np.arange(n)/SR
nz=rs.standard_normal(n); rat=(0.5+0.5*np.sign(np.sin(2*np.pi*24*tt)))*nz*0.05
hum=np.sin(2*np.pi*50*tt)*0.02+np.sin(2*np.pi*100*tt)*0.01
add(0,(rat+hum)*np.minimum(1,tt/0.1))
for at in [0.0,0.5]: # leader pops
    k=np.arange(int(0.08*SR))/SR; add(at,np.sin(2*np.pi*1000*k)*0.12*np.exp(-k*20))
# old-timey music box line during mainframe/crt
for i,m in enumerate([72,76,79,76,74,77,81,77]):
    at=1.0+i*0.375; k=np.arange(int(0.6*SR))/SR
    sig=(np.sin(2*np.pi*mn(m)*k)+0.3*np.sin(2*np.pi*3*mn(m)*k))*np.exp(-k*5)*0.05
    add(at,sig)
# crt typing
for i in range(16): k=np.arange(int(0.02*SR))/SR; add(2.7+i*0.062,rs.standard_normal(len(k))*np.exp(-k*200)*0.06)
# --- 4.0 riser into modern shimmer
k=np.arange(int(1.6*SR))/SR
for m in [60,64,67,72,76]: add(4.0,np.sin(2*np.pi*mn(m)*k)*np.minimum(1,k/0.05)*np.exp(-k*1.2)*0.03, 0.3+0.1*(m%5))
sw=int(0.5*SR); kk=np.arange(sw)/SR; add(3.5,rs.standard_normal(sw)*0.05*(kk/0.5)**2)
# --- hook 5.6-9.0: low drone + type ticks + swell
k=np.arange(int(3.4*SR))/SR
add(5.6,(np.sin(2*np.pi*mn(36)*k)+0.5*np.sin(2*np.pi*mn(43)*k))*np.minimum(1,k/0.4)*0.05)
for i in range(5): kk=np.arange(int(0.02*SR))/SR; add(5.75+i*0.19,np.sin(2*np.pi*2200*kk)*np.exp(-kk*150)*0.05)
sw=int(0.8*SR); kk=np.arange(sw)/SR; add(8.2,rs.standard_normal(sw)*0.06*(kk/0.8)**2)
# --- main track from 9.0 at 120 bpm
H=9.0; BAR=2.0
prog=[[48,55,64,67,71],[45,52,60,64,67],[41,48,57,64,69],[43,50,59,62,67]]
end=D-1.0
k_=0
while H+k_*BAR*2<end:
    a=H+k_*BAR*2; ch=prog[k_%4]; dur=BAR*2+1.2; tt=np.arange(int(dur*SR))/SR
    env=np.minimum(1,tt/0.4)*np.clip((dur-tt)/1.2,0,1)
    for j,m in enumerate(ch):
        f=mn(m); add(a,(np.sin(2*np.pi*f*tt)+0.35*np.sin(2*np.pi*f*1.004*tt+1)+0.1*np.sin(2*np.pi*2*f*tt))*env*0.03,0.25+0.5*j/4)
    tt2=np.arange(int(BAR*2*SR))/SR; add(a,np.sin(2*np.pi*mn(ch[0]-12)*tt2)*np.exp(-tt2*0.6)*0.10)
    k_+=1
def chord_at(x): return prog[int((x-H)//(BAR*2))%4]
x=H; n=0; idx=[0,2,3,4,3,2,1,2]
while x<D-2.5:
    if not (40.5<=x<45.0):
        m=chord_at(x)[idx[n%8]]+12; tt=np.arange(int(0.8*SR))/SR
        add(x,(np.sin(2*np.pi*mn(m)*tt)+0.2*np.sin(2*np.pi*2*mn(m)*tt))*np.exp(-tt*6)*np.minimum(1,tt/0.004)*0.035,0.5+0.3*np.sin(n*0.6))
    n+=1; x+=0.25
def kick(at,v):
    tt=np.arange(int(0.35*SR))/SR; f=45+80*np.exp(-tt*30); add(at,np.sin(2*np.pi*np.cumsum(f)/SR)*np.exp(-tt*9)*v)
def hat(at,v=0.05):
    tt=np.arange(int(0.06*SR))/SR; z=np.diff(np.concatenate([[0],rs.standard_normal(len(tt))])); add(at,z*np.exp(-tt*70)*v,0.6)
x=11.5
while x<D-3:
    soft=40.5<=x<45.0
    kick(x,0.14 if soft else 0.30)
    if not soft: hat(x+0.25); hat(x+0.75,0.035)
    x+=1.0
def impact(at):
    tt=np.arange(int(1.6*SR))/SR; f=38+60*np.exp(-tt*12); add(at,np.sin(2*np.pi*np.cumsum(f)/SR)*np.exp(-tt*2.5)*0.5)
    sw=int(0.5*SR); kk=np.arange(sw)/SR; add(at-0.5,rs.standard_normal(sw)*0.04*(kk/0.5)**2)
for at in [9.0,11.5,26.0,40.5,45.0,49.5]: impact(at)
add(5.6, np.zeros(1))
def blip(at,f,dur=0.12,vol=0.10,f2=None):
    if at is None: return
    n_=int(dur*SR); tt=np.arange(n_)/SR; ff=np.full(n_,f) if f2 is None else np.linspace(f,f2,n_)
    add(at,np.sin(2*np.pi*np.cumsum(ff)/SR)*np.exp(-tt*3/dur)*np.minimum(1,tt/0.003)*vol)
for tp in [33.1,35.1,37.2,63.0]: blip(v_of(tp),1500,0.05,0.10,900)
for i in range(5): blip(v_of(25.6+i*0.95),mn(84) if i<4 else mn(70),0.16,0.05)
for T in [39.3,64.3]:
    v=v_of(T)
    for d,m in [(0,76),(0.09,79),(0.18,84)]: blip(v+d,mn(m),0.9,0.06)
for T in [20.6,44.6]: blip(v_of(T),mn(79),0.25,0.05,mn(84))
blip(v_of(69.4),mn(72),0.35,0.06)
t=np.arange(N)/SR; fade=np.minimum(1,t/0.05)*np.clip((D-t)/2.5,0,1)
out=np.stack([L*fade,R*fade],1); out/=np.abs(out).max(); out*=0.7
w=wave.open('music2.wav','wb'); w.setnchannels(2); w.setsampwidth(2); w.setframerate(SR); w.writeframes((out*32767).astype('<i2').tobytes()); w.close(); print('ok')
