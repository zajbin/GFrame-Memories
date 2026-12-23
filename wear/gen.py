from pathlib import Path
p=Path('face/res/raw/watchface.xml')
s=Path('face/base.xml').read_text().replace('ff91dca0','ffffffff').replace('x="254" y="409"','x="254" y="404"')
a=s.index('<Group name="time"');b=s.index('<Group name="ambientTime"')
fonts=[]
def part(k,side,x,w,source):
 f='cy'+str(k)+side
 return f'<PartText x="{x}" y="313" width="{w}" height="96"><Text align="CENTER"><BitmapFont family="{f}" size="77"><Template>%s<Parameter expression="[{source}]"/></Template></BitmapFont></Text></PartText>'
def dial(k):
 return part(k,'h',98,121,'HOUR_0_23_Z')+f'<PartImage x="213" y="323" width="24" height="77"><Image resource="cy{k}h10"/></PartImage>'+part(k,'h' if k in (3,4) else 'm',231,121,'MINUTE_Z')
for k in range(1,7):
 for side in ('h' if k in (3,4) else 'hm'):
  f='cy'+str(k)+side
  fonts.append(f'<BitmapFont name="{f}">'+''.join(f'<Character name="{n}" resource="{f}{n}" width="68" height="96"/>' for n in range(10))+'</BitmapFont>')
slot='''<ComplicationSlot slotId="4" name="style" displayName="photos" isCustomizable="FALSE" x="0" y="0" width="450" height="450" supportedTypes="SHORT_TEXT EMPTY">
<DefaultProviderPolicy primaryProvider="io.github.terry.gframe.sync/io.github.terry.gframe.Style" primaryProviderType="SHORT_TEXT" defaultSystemProvider="EMPTY" defaultSystemProviderType="EMPTY"/>
<BoundingBox x="0" y="0" width="450" height="450"/>
<Complication type="SHORT_TEXT"><Condition><Expressions>
'''+''.join(f'<Expression name="s{k}">[COMPLICATION.TEXT] == "S{k}"</Expression>\n' for k in range(2,7))+'</Expressions>\n'+''.join(f'<Compare expression="s{k}">'+dial(k)+'</Compare>\n' for k in range(2,7))+'<Default>'+dial(1)+'''</Default></Condition></Complication>
<Complication type="EMPTY">'''+dial(1)+'''</Complication>
<Variant mode="AMBIENT" target="alpha" value="0"/></ComplicationSlot>
'''
s=s[:a]+slot+s[b:]
p.write_text(s.replace('<Scene','<BitmapFonts>\n'+'\n'.join(fonts)+'</BitmapFonts>\n<Scene'))
