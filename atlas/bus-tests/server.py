# A stand-in for bct.tmix.se: real schedules moved 30 weeks ahead so they cover today, and made-up live times that fit them.
import http.server,zipfile,io,csv,datetime,time,re,functools
W=datetime.timedelta(weeks=30); D='/tmp/gtfs/all/'
def mv(s): d=datetime.date(int(s[:4]),int(s[4:6]),int(s[6:]))+W; return d.strftime('%Y%m%d')
@functools.lru_cache(None)
def gtfs(i):
    z=zipfile.ZipFile(D+i+'.zip'); o=io.BytesIO(); n=zipfile.ZipFile(o,'w',zipfile.ZIP_DEFLATED)
    for f in z.namelist():
        b=z.read(f).decode('utf-8-sig')
        if f=='calendar_dates.txt' or f=='feed_info.txt': b=re.sub(r'(?<=,)(20\d{6})(?=[,\r\n]|$)',lambda m:mv(m[1]),b)
        n.writestr(f,b)
    n.close(); return o.getvalue()
def num(v):
    v&=(1<<64)-1; o=b''
    while v>127: o+=bytes([v&127|128]); v>>=7
    return o+bytes([v])
def m(*k):
    o=b''
    for f,v in zip(k[::2],k[1::2]):
        if isinstance(v,int): o+=num(f<<3)+num(v)
        else:
            v=v.encode() if isinstance(v,str) else v; o+=num(f<<3|2)+num(len(v))+v
    return o
@functools.lru_cache(None)
def trips(i):
    z=zipfile.ZipFile(io.BytesIO(gtfs(i))); R=lambda f:csv.DictReader(io.TextIOWrapper(z.open(f),'utf-8-sig')); t0=(datetime.datetime.now(datetime.timezone.utc)-datetime.timedelta(hours=7)); day=t0.strftime('%Y%m%d')
    on={r['service_id'] for r in R('calendar_dates.txt') if r['date']==day}; ids={r['trip_id']:[] for r in R('trips.txt') if r['service_id'] in on}
    for r in R('stop_times.txt'):
        if r['trip_id'] in ids: ids[r['trip_id']].append(r)
    return day,ids
def tu(i):
    day,ids=trips(i); now=int(time.time()); e=[]; n=0; sec=(now-7*3600)%86400
    for k,rows in ids.items():
        if not rows: continue
        h,q,_=map(int,rows[0]['departure_time'].split(':')); h2,q2,_=map(int,rows[-1]['departure_time'].split(':'))
        if h*3600+q*60>sec+5400 or h2*3600+q2*60<sec-600: continue
        n+=1; T=dict(c=m(1,k,3,day),x=m(1,k,3,day,4,3)); kind=n%7
        if kind==0: u=m(1,T['x'])
        elif kind==1: continue
        elif kind==2: r=rows[len(rows)//2]; u=m(1,T['c'],2,m(1,int(rows[0]['stop_sequence']),3,m(1,0)),2,m(1,int(r['stop_sequence']),4,r['stop_id'],5,1))
        else: u=m(1,T['c'],2,m(1,int(rows[0]['stop_sequence']),4,rows[0]['stop_id'],3,m(1,[0,240,-60,660][kind-3])))
        e+=[2,m(1,str(n),3,u)]
    return m(1,m(1,'2.0',3,now),*e)
def al(i): return m(1,m(1,'2.0',3,int(time.time())),2,m(1,'a',5,m(5,m(2,'4-VIC'),5,m(2,'1-QUE'),10,m(1,m(1,'Route 4 detour: Fort St closed',2,'en')),11,m(1,m(1,'Made up for this test. Fort St is closed between Cook St and Linden Ave. Buses use Yates St instead. Board at the stop on Yates St at Cook St.',2,'en')))))
class H(http.server.BaseHTTPRequestHandler):
    def do_GET(s):
        i=s.path.split('=')[-1]; b=gtfs(i) if 'gtfs/?' in s.path else tu(i) if 'tripupdates' in s.path else al(i)
        print(s.path,len(b),flush=True); s.send_response(200); s.send_header('Content-Length',str(len(b))); s.end_headers(); s.wfile.write(b)
    def log_message(s,*a): pass
if __name__=='__main__': http.server.ThreadingHTTPServer(('127.0.0.1',8077),H).serve_forever()
