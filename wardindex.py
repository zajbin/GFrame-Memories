"""Generate updates/wards.gz for the current upstream ZIP. No map in APK."""
import json,sys,zipfile,struct,gzip,os
path=sys.argv[1]
os.makedirs('updates',exist_ok=True)
with zipfile.ZipFile(path) as z,gzip.open('updates/wards.gz','wb') as out:
    wards=[i for i in z.infolist() if '/wards/' in i.filename and i.filename.endswith('.geojson')]
    provinces={i.filename.split('/')[1]:json.loads(z.read(i))['features'][0]['properties']['fullName'].replace('Thành phố ','TP. ') for i in z.infolist() if i.filename.endswith('.geojson') and '/wards/' not in i.filename}
    out.write(struct.pack('>iii',os.path.getsize(path),len(provinces),len(wards)))
    for n in provinces.values():
        b=n.encode()
        out.write(struct.pack('>H',len(b))+b)
    for i in wards:
        f=json.loads(z.read(i))
        out.write(struct.pack('>6iB',*[round(c*1000000) for c in f['bbox']],i.header_offset,i.compress_size+len(i.filename.encode())+46,list(provinces).index(i.filename.split('/')[1])))
