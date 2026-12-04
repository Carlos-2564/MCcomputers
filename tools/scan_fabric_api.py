import io
import zipfile

path = r'D:\MCTerminal\dist\fabric-api-0.165.0+26.3.jar'
z = zipfile.ZipFile(path)
top = z.namelist()
print('top entries:', len(top))
print([n for n in top if n.endswith('.jar')][:10])
print([n for n in top if not n.startswith('META-INF/jars')][:20])
