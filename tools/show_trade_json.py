import zipfile

z = zipfile.ZipFile(r'D:\MCTerminal\dist\ftest\client-26.3.jar')
for n in ['data/minecraft/villager_trade/librarian/1/paper_emerald.json',
          'data/minecraft/villager_trade/librarian/2/book_emerald.json',
          'data/minecraft/tags/villager_trade/librarian/level_1.json',
          'data/minecraft/trade_set/librarian/level_1.json']:
    print('=====', n)
    print(z.read(n).decode('utf-8'))
