# the same question answered the slow way, straight from the GTFS files
import csv,io,zipfile,datetime,collections,sys
out=[]
for f in('48','21','13'):
    z=zipfile.ZipFile(sys.argv[1]+f'/{f}.zip'); R=lambda n:list(csv.DictReader(io.TextIOWrapper(z.open(n),'utf-8-sig')))
    off=-6 if f=='21' else -7; days=collections.defaultdict(set); ds=[]
    for r in R('calendar_dates.txt'): d=datetime.date(int(r['date'][:4]),int(r['date'][4:6]),int(r['date'][6:])); days[d].add(r['service_id']); ds.append(d)
    first=min(ds); e=R('feed_info.txt')[0]['feed_end_date']; end=min(max(ds),datetime.date(int(e[:4]),int(e[4:6]),int(e[6:])))
    trips={r['trip_id']:r for r in R('trips.txt')}; st=R('stop_times.txt'); last={}
    for r in st: last[r['trip_id']]=max(last.get(r['trip_id'],0),int(r['stop_sequence']))
    by=collections.defaultdict(list)
    for r in st:
        if r['pickup_type']!='1' and int(r['stop_sequence'])!=last[r['trip_id']]: by[r['stop_id']].append(r)
    for h in(0,8,23):
        base=lambda d:int((datetime.datetime(d.year,d.month,d.day,tzinfo=datetime.timezone.utc)-datetime.timedelta(hours=off)).timestamp())
        t0=first+datetime.timedelta(5); now=base(t0)+h*3600+600
        for s in [r['stop_id'] for r in R('stops.txt') if r['stop_lat']][::9]:
            l=[]
            for k in range(-1,8):
                d=t0+datetime.timedelta(k)
                if d>end: continue
                for r in by[s]:
                    t=trips[r['trip_id']]
                    if t['service_id'] in days[d]:
                        H,M,_=map(int,r['departure_time'].split(':')); w=base(d)+H*3600+M*60
                        if w>=now-30: l.append((w,f"{f} {h} {s} {w} {t['route_id']} {(r['stop_headsign'] or t['trip_headsign']).strip()}"))
            l.sort(); cut=[x[0] for x in l[:5]]
            out.append((f,h,s,cut,{x[1] for x in l}))
got=collections.defaultdict(list)
for l in open('/tmp/bus/out/java.txt',encoding='utf-8'): p=l.rstrip('\n').split(' ',5); got[p[0],int(p[1]),p[2]].append((int(p[3]),l.rstrip('\n')))
bad=0;n=0
for f,h,s,cut,all_ in out:
    g=got.get((f,h,s),[]); n+=len(g)
    if [x[0] for x in g]!=cut or any(x[1].strip() not in {y.strip() for y in all_} for x in g): bad+=1; print('differs',f,h,s,cut,g[:3]) if bad<4 else None
print(len(out),'boards,',n,'departures,',bad,'differ')
