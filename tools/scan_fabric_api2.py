import io
import zipfile

outer = zipfile.ZipFile(r'D:\MCTerminal\dist\fabric-api-0.165.0+26.3.jar')
hits = []
for name in outer.namelist():
    if not name.endswith('.jar'):
        continue
    data = outer.read(name)
    inner = zipfile.ZipFile(io.BytesIO(data))
    for n in inner.namelist():
        if 'Trade' in n or 'Villager' in n:
            hits.append(name.split('/')[-1] + ' :: ' + n)

print(len(hits))
for h in hits[:40]:
    print(h)
