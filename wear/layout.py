from pathlib import Path
import sys,xml.etree.ElementTree as ET
p=Path(sys.argv[1])
s=p.read_text()
# Optical margins for 80% and 24/12 on the 450-unit face.
for x,new,token,align in [('118','238','[DAY_Z]','END'),('254','131','[BATTERY_PERCENT]','START')]:
    line,=[l for l in s.splitlines() if token in l and '<PartText ' in l]
    assert f'x="{x}"' in line and 'align="CENTER"' in line
    s=s.replace(line,line.replace(f'x="{x}"',f'x="{new}"').replace('align="CENTER"',f'align="{align}"'))
assert s.count('<PartImage x="0" y="-43"')==2
s=s.replace('<PartImage x="0" y="-43"','<PartImage x="0" y="0"')
ET.fromstring(s)
p.write_text(s)
