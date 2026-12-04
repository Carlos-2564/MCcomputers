"""Generates the librarian "buy dollars with emeralds" trades.

Vanilla 1.21.5+ keeps villager trades in the data pack:
  data/<ns>/villager_trade/<profession>/<level>/<name>.json   one trade
  data/minecraft/tags/villager_trade/<profession>/level_<n>.json   the pool for that level
A trade_set then samples `amount` entries out of that pool, so adding our ids to the vanilla
tags is enough - no java needed and no vanilla file is overwritten.
"""

import io
import json
import os

ROOT = os.path.join(
    os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "src", "main", "resources"
)

# level -> (emeralds wanted, dollars given, max uses, xp)
TRADES = {
    1: (1, 3, 16, 2),
    2: (2, 7, 12, 5),
    3: (3, 11, 12, 10),
    4: (4, 15, 8, 15),
    5: (8, 32, 6, 20),
}

NAMES = {
    1: 'emerald_dollars',
    2: 'emerald_2_dollars',
    3: 'emerald_3_dollars',
    4: 'emerald_4_dollars',
    5: 'emerald_8_dollars',
}


def write(path, payload):
    full = os.path.join(ROOT, path)
    os.makedirs(os.path.dirname(full), exist_ok=True)
    with io.open(full, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(payload, f, indent=2, ensure_ascii=False)
        f.write('\n')
    print('wrote', path)


for level, (wants, gives, uses, xp) in TRADES.items():
    name = NAMES[level]
    write('data/mccomputer/villager_trade/librarian/%d/%s.json' % (level, name), {
        'wants': {'id': 'minecraft:emerald', 'count': wants},
        'gives': {'id': 'mccomputer:dollar', 'count': gives},
        'max_uses': uses,
        'xp': xp,
        'reputation_discount': 0.05,
    })
    # Merge our id into the vanilla pool for this level (replace defaults to false = append).
    write('data/minecraft/tags/villager_trade/librarian/level_%d.json' % level, {
        'values': ['mccomputer:librarian/%d/%s' % (level, name)],
    })

print('done')
