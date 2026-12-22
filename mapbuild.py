"""Build the offline map with Python 3 and Shapely 2."""
import hashlib,json,os,re,struct,unicodedata,urllib.request,zipfile,zlib
from shapely.geometry import shape
os.makedirs('build/assets',exist_ok=True)
def get(name,url,digest):
    path='build/'+name
    if not os.path.exists(path): urllib.request.urlretrieve(url,path)
    if hashlib.sha256(open(path,'rb').read()).hexdigest()!=digest: raise ValueError('Check upstream map version: '+name)
    return path
wards=get('wards.zip','https://raw.githubusercontent.com/ThangLeQuoc/vietnamese-provinces-database/master/json/vn_provinces_wards_geojson.zip','3e44d87ec775fea9159b2d8625add8d81aa7ea1dc8fe0d89b772b34d488353ee')
districts=get('district.json','https://www.geoboundaries.org/data/snapshots/1c423398df24ddf6e730b116567d2181c9782778d0459c3f3b76ca2f9f12b6bc/gbOpen/VNM/ADM2/geoBoundaries-VNM-ADM2.geojson','05982368fc486fda2a73fac95a3db861bcc4cbda531011400f710990af24d52e')
names=json.load(open('district-names.json'))
def key(s):return re.sub('[^a-z0-9]','',unicodedata.normalize('NFD',s.lower().replace('đ','d')))
records=[]
def record(feature,title):
    geom=shape(feature['geometry']).simplify(.00007,preserve_topology=False)
    for g in (geom.geoms if geom.geom_type=='MultiPolygon' else [geom]):
        if g.is_empty:continue
        data=bytearray(title.encode()+b'\n')
        for ring in [g.exterior,*g.interiors]:
            pts=list(ring.coords)
            data.extend(struct.pack('>i',len(pts)))
            for x,y,*_ in pts:data.extend(struct.pack('>ii',round(x*100000),round(y*100000)))
        records.append(([round(v*100000) for v in g.bounds],zlib.compress(data)))
with zipfile.ZipFile(wards) as z:
    provinces={}
    for path in z.namelist():
        if path.endswith('geojson') and '/wards/' not in path:
            provinces[path.split('/')[1]]=json.loads(z.read(path))['features'][0]['properties']['fullName'].replace('Thành phố ','TP. ')
    for path in z.namelist():
        if '/wards/' in path and path.endswith('geojson'):
            f=json.loads(z.read(path))['features'][0]
            record(f,f['properties']['fullName']+'|'+provinces[path.split('/')[1]])
for f in json.load(open(districts))['features']:
    name=f['properties']['shapeName']
    record(f,names.get(key(name),name))
with open('build/assets/vietnam.bin','wb') as out:
    out.write(struct.pack('>i',len(records)))
    offset=4+24*len(records)
    for bounds,b in records:
        out.write(struct.pack('>6i',*bounds,offset,len(b)))
        offset+=len(b)
    for _,b in records:out.write(b)
print(len(records),offset)
