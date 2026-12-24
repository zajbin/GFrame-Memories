from pathlib import Path
import sys,xml.etree.ElementTree as ET
p=Path(sys.argv[1])
s=p.read_text()
for x,new,token in [('118','254','[DAY_Z]'),('254','118','[BATTERY_PERCENT]')]:
    line,=[l for l in s.splitlines() if token in l and '<PartText ' in l]
    assert f'x="{x}"' in line
    s=s.replace(line,line.replace(f'x="{x}"',f'x="{new}"'))
ET.fromstring(s)
p.write_text(s)
