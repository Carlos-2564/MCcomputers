import zipfile

z = zipfile.ZipFile(r'D:\MCTerminal\dist\ftest\client-26.3.jar')
names = z.namelist()
for pat in ('villager_trade', 'trade_set', 'trades/', '/trade/', 'item_cost'):
    hits = [n for n in names if pat in n]
    print('==', pat, len(hits))
    for h in hits[:15]:
        print('   ', h)

print()
print('--- sample: any json under data/minecraft/villager*')
for n in names:
    if n.startswith('data/minecraft/') and ('villager' in n or 'trade' in n):
        print('   ', n)
