import sys,zlib,struct,json
def run(f):
    d=open(f,'rb').read(); d=zlib.decompress(d[8:]) if d[:3]==b'CWS' else d[8:]
    n=d[0]>>3; p=(5+4*n+7)//8+4
    root={}
    while p<len(d):
        h=struct.unpack_from('<H',d,p)[0];p+=2;t,l=h>>6,h&63
        if l==63: l=struct.unpack_from('<I',d,p)[0];p+=4
        if t in(12,59): act(d[p+(2 if t==59 else 0):p+l],root)
        p+=l
    return root
def act(b,root):
    pool=[];st=[];i=0;regs={}
    while i<len(b):
        op=b[i];i+=1;data=b''
        if op>=0x80:
            l=struct.unpack_from('<H',b,i)[0];i+=2;data=b[i:i+l];i+=l
        if op==0x88: pool=[s.decode('utf8','replace') for s in data[2:].split(b'\0')[:-1]]
        elif op==0x96:
            j=0
            while j<len(data):
                k=data[j];j+=1
                if k==0: e=data.index(b'\0',j);st.append(data[j:e].decode('utf8','replace'));j=e+1
                elif k==1: st.append(struct.unpack_from('<f',data,j)[0]);j+=4
                elif k in(2,3): st.append(None)
                elif k==4: st.append(regs.get(data[j]));j+=1
                elif k==5: st.append(bool(data[j]));j+=1
                elif k==6: st.append(struct.unpack('<d',data[j+4:j+8]+data[j:j+4])[0]);j+=8
                elif k==7: st.append(struct.unpack_from('<i',data,j)[0]);j+=4
                elif k==8: st.append(pool[data[j]]);j+=1
                elif k==9: st.append(pool[struct.unpack_from('<H',data,j)[0]]);j+=2
        elif op==0x87: regs[data[0]]=st[-1]
        elif op==0x17: st.pop()
        elif op==0x1C: nm=st.pop(); st.append(root.setdefault(nm,{}))
        elif op==0x4E: m=st.pop();o=st.pop(); st.append(o.setdefault(str(m),{}) if isinstance(o,dict) else None)
        elif op in(0x43,):
            c=int(st.pop());o={}
            for _ in range(c): v=st.pop();k=st.pop();o[str(k)]=v
            st.append(o)
        elif op==0x42:
            c=int(st.pop());st.append([st.pop() for _ in range(c)])
        elif op==0x40:
            nm=st.pop();c=int(st.pop())
            for _ in range(c): st.pop()
            st.append({})
        elif op==0x4F:
            v=st.pop();k=st.pop();o=st.pop()
            if isinstance(o,dict): o[str(k)]=v
        elif op==0x1D: v=st.pop();k=st.pop();root[k]=v
def flat(o,path=''):
    if isinstance(o,dict):
        for k,v in o.items(): yield from flat(v,path+'.'+k if path else k)
    else: yield path,o
if __name__=='__main__':
    import re
    for f in sys.argv[2:]:
        r=run(f)
        for k,v in flat(r):
            if re.search(sys.argv[1],k+'='+str(v)): print(k,'=',str(v)[:200])
