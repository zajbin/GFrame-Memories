from pathlib import Path
import sys,xml.etree.ElementTree as ET
p=Path(sys.argv[1])
s=p.read_text()

# Fixed shifts per atlas, including the widest outer digits.
rows=[l for l in s.splitlines() if 'x="98" y="313"' in l]
assert len(rows)==7
for line in rows:
    k=int(line.split('family="cy')[1][0])
    dy=[0,24,18,21,21,16,16][k]
    s=s.replace(line,line.replace('y="313"',f'y="{313+dy}"').replace('y="323"',f'y="{323+dy}"'))
# Inset both arcs and clear the outer clock digits.
for token,angle in [('[DAY_Z]',130),('[BATTERY_PERCENT]',230)]:
    line,=[l for l in s.splitlines() if token in l and '<PartText ' in l]
    part=ET.fromstring(line)
    part.attrib.update(x="0",y="0",width="450",height="450")
    arc=part.find("Text")
    arc.tag="TextCircular"
    arc.attrib.update(centerX="225",centerY="225",width="422",height="422",
        direction="COUNTER_CLOCKWISE",startAngle=str(round(angle+12,2)),
        endAngle=str(round(angle-12,2)),align="CENTER")
    arc.find("Font").attrib.update(size="22",weight="LIGHT")
    s=s.replace(line,ET.tostring(part,encoding="unicode"))
assert s.count('<PartImage x="0" y="-43"')==2
s=s.replace('<PartImage x="0" y="-43"','<PartImage x="0" y="0"')
ET.fromstring(s)
p.write_text(s)
