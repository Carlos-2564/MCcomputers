import io
import zipfile

z = zipfile.ZipFile(r'D:\MCTerminal\dist\ftest\client-26.3.jar')
names = z.namelist()
print('total', len(names))
for pat in ('trade', 'villager', 'profession'):
    hits = [n for n in names if pat in n.lower()]
    print('==', pat, len(hits))
    for h in hits[:25]:
        print('   ', h)
