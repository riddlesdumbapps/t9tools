"""Atlas map looks: writes colors.mapcss for each look from CoMaps' own, then builds the drawing rules."""
import re, os, subprocess, sys, shutil
C=os.environ.get('COMAPS') or sys.exit('set COMAPS to the CoMaps folder'); HERE=os.path.dirname(os.path.abspath(__file__))
def mix(a,b,t):
    f=lambda s:[int(s[i:i+2],16) for i in (1,3,5)]
    return '#%02X%02X%02X'%tuple(round(x*(1-t)+y*t) for x,y in zip(f(a),f(b)))
def look(bg, water, park, wood, build, minor, motor, trunk, prim, sec, case, text, halo, urban, *, dark=False, casing=None, rail=None, food, culture, hotel, shop, fun, sand, path):
    d={}; ink='#FFFFFF' if dark else '#000000'
    def s(v,*k):
        for x in k: d[x]=v
    s(bg,'background0','background1')
    s(mix(text,bg,.35),'border_country'); s(mix(text,bg,.5),'border_region','indigenous_lands')
    s(mix(water,park,.12),'water_bad'); s(water,'water')
    for i,n in enumerate('wetland_tidal wetland_tidal_saltmarsh wetland_saltmarsh wetland_marsh wetland_fen wetland_bog wetland_reedbed wetland_swamp wetland_mangrove'.split()): s(mix(water,park,.3+.06*i),n)
    s(mix(bg,'#FFFFFF' if not dark else '#7F93AD',.9 if not dark else .35),'glacier')
    s(sand,'beach','sand','desert'); s(mix(bg,text,.10),'barerock'); s(mix(bg,text,.13),'scree')
    def veg(n,c,lv):
        s(c,n)
        for i,z in enumerate(lv): s(mix(c,bg,.08*(i+1)),'%s_%d'%(n,z))
    veg('residential_garden',mix(bg,park,.35),(13,12)); veg('park',park,(13,12,11,10)); veg('heath',mix(park,bg,.15),(13,12,11)); veg('grass',mix(park,bg,.1),(13,12,11)); veg('flowers',park,(13,12,11,10))
    veg('golf',mix(park,wood,.3),(13,12)); veg('allotments',mix(park,bg,.35),(13,12)); veg('scrubs',mix(park,wood,.5),(13,12,11)); veg('woods',wood,(13,12,11,10)); s(mix(wood,ink,.35),'protected_nature','hedge')
    s(urban,'general_area','industrial','construction_area','railway_platform','parking','aerodrome0'); s(mix(bg,minor,.5),'pedestrian_area')
    s(mix(urban,culture,.10),'university'); s(mix(urban,'#F0506E',.12),'hospital'); s(mix(park,bg,.3),'sport0','sport1','sport2','playground'); s(mix(bg,park,.30),'farmland','farmyard')
    for i in range(1,6): s(mix(urban,'#6C86B0',.06*i+.1),'aerodrome%d'%i)
    s(mix(bg,text,.35),'fence','cliff'); s(build,'building0'); s(mix(build,ink,.02),'building1'); b=mix(build,text,.16); s(b,'building_border0','building_border1','historic_wall')
    s(mix(bg,build,.3),'indoor_room'); s(mix(bg,park,.2),'indoor_area'); s(mix(bg,park,.3),'indoor_corridor'); s(mix(bg,text,.5),'indoor_wall'); s(text,'indoor_perimeter')
    s(motor,'motorway0','motorway1'); s(trunk,'trunk0','trunk1'); s(prim,'primary0','primary1','primary2'); s(sec,'secondary0','secondary1'); s(minor,'tertiary','residential'); s(mix(minor,bg,.3),'pedestrian','footway')
    k=casing or .18
    for n,c in (('motorway1',motor),('trunk1',trunk),('primary1',prim),('primary2',prim),('secondary0',sec),('secondary1',sec)): s(mix(c,case,k),n+'_border')
    s(case,'minor_road_border'); s('#A3AEEB' if not dark else '#5A66B0','cycleway'); s(path,'track','path','bridleway'); s(mix(path,ink,.3),'path_expert'); s(mix(bg,text,.25),'construction')
    s(mix(bg,minor,.3),'bridge_background'); s(mix(bg,text,.14),'bridge_casing','bridge_minor_road_border')
    for n,c in (('motorway',motor),('trunk',trunk),('primary',prim),('secondary',sec),('tertiary',minor),('residential',minor)): s(mix(c,bg,.4),n+'_tunnel'); s(mix(bg,text,.4),n+'_tunnel_casing')
    r=rail or mix(bg,text,.35); s(r,'railway','tram','railway_tourism','powerline','aerialway','railway_tunnel'); s(mix(r,bg,.35),'railway_light'); s(bg,'railway_dash'); s(mix(water,'#1F6FB5',.5),'ferry')
    s(text,'label_dark','subway_label'); s(mix(text,bg,.1),'label_medium','poi_label'); s(mix(text,bg,.18),'label_light','city_label','neutral_label'); s(halo,'label_halo_medium','label_halo_light','halo_park_label')
    s(mix(text,bg,.38),'country_label','state_label','district_label'); s(mix(text,bg,.35),'housenumber','building_label')
    s(food,'food_label'); s(culture,'culture_label','indigenous_label'); s(hotel,'hotel_label'); s(shop,'shop_label'); s(fun,'entertainment_label'); s(mix(culture,text,.3),'industry_label')
    return d
L={
 'clean':('light',look('#F5F6F8','#A6D4F2','#C9EBCB','#B2DFB8','#E3E6EB','#FFFFFF','#8E9DB8','#A9B5CB','#C3CCDC','#D9DFEA','#7C8799','#1F2733','#FFFFFF','#ECEEF2',food='#D9571E',culture='#6D52C2',hotel='#B23A7F',shop='#3567C9',fun='#C93A5B',sand='#F7EFC9',path='#8A94A6',casing=.35)),
 'fresh':('light',look('#FAFBFC','#7FD3F0','#B4EBB0','#95DC9B','#E6E8F0','#FFFFFF','#FF7D8A','#FF9A8F','#FFC94A','#FFE08A','#6B7690','#1B2340','#FFFFFF','#F0F1F6',food='#E0521A',culture='#7A4FD0',hotel='#C23488',shop='#2F62D9',fun='#D13360',sand='#FFF2B8',path='#8790AC',casing=.15)),
 'bold':('light',look('#FFFFFF','#8CC8F5','#C4EEC2','#A5E0A8','#DDE1E8','#8993A3','#14181F','#2A303A','#3D4552','#596373','#14181F','#000000','#FFFFFF','#F0F2F5',food='#B83C00',culture='#4B2DA8',hotel='#98186B',shop='#0E46B8',fun='#B01540',sand='#FFF0A8',path='#4A5261',casing=.3)),
 'paper':('light',look('#FBF4DF','#A8D5DC','#D3E3AE','#BBD48F','#E6D9BC','#FFFFFF','#D9463B','#E8743B','#F6C23C','#FBDD7A','#8C7A55','#3B2F22','#FFF9EA','#F4EAD0',food='#C24A17',culture='#6B4A9E',hotel='#A0356A',shop='#2C5E9E',fun='#B8362F',sand='#F6E3A4',path='#9A7B50',casing=.3)),
 'night':('dark',look('#151B26','#1E3E5F','#1B352E','#1A3B2F','#232C3B','#3A4659','#7487A8','#687A9A','#5C6D8B','#4F5E79','#0A0E15','#DCE4F0','#0E131B','#1B2330',dark=True,food='#F0955F',culture='#A993F0',hotel='#E58AC0',shop='#85A9F5',fun='#F08AA0',sand='#383826',path='#6C7C95',casing=.35)),
}
def build(name):
    kind,d=L[name]; w=os.path.join(HERE,'w',name); shutil.rmtree(w,ignore_errors=True); os.makedirs(w+'/data/styles')
    for f in os.listdir(C+'/data'):
        p=C+'/data/'+f
        if os.path.isfile(p) and f.endswith(('.txt','.csv')) and not f.startswith('drules'): shutil.copy(p,w+'/data/')
    shutil.copytree(C+'/data/styles/default',w+'/data/styles/default',ignore=shutil.ignore_patterns('symbols'))
    p=w+'/data/styles/default/%s/colors.mapcss'%kind; s=open(p).read(); known=set(re.findall(r'^@(\w+):',s,re.M)); bad=set(d)-known
    if bad: sys.exit('unknown '+str(bad))
    s=re.sub(r'^@(\w+):\s*(#\w+);',lambda m:'@%s: %s;'%(m[1],d.get(m[1],m[2])),s,flags=re.M); open(p,'w').write(s); print(name,'kept:',sorted(known-set(d)))
    subprocess.run([sys.executable,C+'/tools/kothic/src/libkomwm.py','--txt','-s',w+'/data/styles/default/%s/style.mapcss'%kind,'-o',w+'/data/drules_proto_default_'+kind,'-p',w+'/data/styles/default/include/'],check=True,stdout=subprocess.DEVNULL)
if __name__=='__main__':
    for n in sys.argv[1:] or L: build(n)
