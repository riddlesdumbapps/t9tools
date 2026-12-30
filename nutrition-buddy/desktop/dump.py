"""Turns a CodeJetNet/food-data SQLite file into rows for MakePack. Usage: dump.py foods.db generic|plain"""
import sqlite3,sys
d=sqlite3.connect(f'file:{sys.argv[1]}?mode=ro',uri=True);port={}
c=lambda x:'' if x is None else str(x).replace('\t',' ').replace('\n',' ').replace('\r',' ')
if sys.argv[2]=='generic':
    for i,s,g in d.execute("select food_id,description,grams from portions where description<>'Quantity not specified' and grams>0"):
        port.setdefault(i,[]).append(f"{g:g}={c(s).replace('|',' ')}")
w='' if sys.argv[2]=='generic' else 'where barcode is not null'
out=sys.stdout.buffer
for r in d.execute(f"select id,barcode,name,brand,serving_desc,serving_size,serving_unit,n1008,n1003,n1005,n1004,n1079,n2000,n1093 from foods {w} order by barcode is not null,cast(barcode as integer),id"):
    out.write(('\t'.join(map(c,r[1:]))+'\t'+'|'.join(port.get(r[0],[])[:12])+'\n').encode())
