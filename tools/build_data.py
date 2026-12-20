# Zostaví kompaktné dáta pre appku z GTFS cestovných poriadkov DPB.
# Spúšťať: python3 -I tools/build_data.py <priečinok s rozbaleným GTFS> data.json [YYYYMMDD]
# Reprezentatívny pracovný deň, sobotu a nedeľu vyberá od dnešného dňa (alebo dátumu v 3. argumente).
import csv, json, sys, collections, datetime

src, out = sys.argv[1], sys.argv[2]
rd = lambda f: list(csv.DictReader(open(f'{src}/{f}', encoding='utf-8-sig')))

def tmin(t):
    h, m, s = (int(x) for x in t.split(':'))
    return h * 60 + m + (1 if s >= 30 else 0)

# ---- služby aktívne v daný deň ----
cal = {c['service_id']: c for c in rd('calendar.txt')}
exc = collections.defaultdict(dict)
for e in rd('calendar_dates.txt'):
    exc[e['date']][e['service_id']] = e['exception_type']
WD = ['monday', 'tuesday', 'wednesday', 'thursday', 'friday', 'saturday', 'sunday']
def active(date):
    ds = date.strftime('%Y%m%d'); act = set()
    for sid, c in cal.items():
        if c['start_date'] <= ds <= c['end_date'] and c[WD[date.weekday()]] == '1': act.add(sid)
    for sid, t in exc.get(ds, {}).items():
        if t == '1': act.add(sid)
        elif t == '2': act.discard(sid)
    return act
# ---- platnosť feedu a výber dní ----
try:
    fi = rd('feed_info.txt')[0]; VALID = [fi['feed_start_date'], fi['feed_end_date']]
except Exception:
    VALID = [min(c['start_date'] for c in cal.values()), max(c['end_date'] for c in cal.values())]
pd = lambda s: datetime.date(int(s[:4]), int(s[4:6]), int(s[6:]))
today = pd(sys.argv[3]) if len(sys.argv) > 3 else datetime.date.today()
HOLI = {'01-01', '01-06', '12-24', '12-25', '12-26'}
def kind(d):
    if d.strftime('%m-%d') in HOLI: return None   # sviatky radšej nepoužiť ako vzor
    return 'su' if d.weekday() == 6 else 'sa' if d.weekday() == 5 else 'wd'
v0, v1 = pd(VALID[0]), pd(VALID[1])
start = min(max(today, v0), v1)
cands = [start + datetime.timedelta(days=i) for i in range(0, (v1 - start).days + 1)]
cands += [start - datetime.timedelta(days=i) for i in range(1, (start - v0).days + 1)]
DAYS = {}
for d in cands:
    k = kind(d)
    if k and k not in DAYS and active(d): DAYS[k] = d
    if len(DAYS) == 3: break
for k in ('wd', 'sa', 'su'):
    if k not in DAYS: sys.exit(f'Vo feede som nenašiel deň typu {k}.')
act = {k: active(d) for k, d in DAYS.items()}

# ---- zastávky: nástupištia zoskupené podľa kódu zastávky ----
stops = rd('stops.txt')
areas, area_of_code, plats, plat_idx = [], {}, [], {}
by_code = collections.defaultdict(list)
for s in stops: by_code[s['stop_code']].append(s)
for code, ss in sorted(by_code.items(), key=lambda x: x[1][0]['stop_name'].strip()):
    name = collections.Counter(s['stop_name'].strip() for s in ss).most_common(1)[0][0]
    lat = sum(float(s['stop_lat']) for s in ss) / len(ss); lon = sum(float(s['stop_lon']) for s in ss) / len(ss)
    area_of_code[code] = len(areas); areas.append([name, round(lat, 5), round(lon, 5)])
    for s in ss:
        plat_idx[s['stop_id']] = len(plats)
        plats.append([area_of_code[code], round(float(s['stop_lat']), 5), round(float(s['stop_lon']), 5), s['platform_code'] or ''])

# ---- linky ----
routes = {r['route_id']: r for r in rd('routes.txt')}
lines, line_idx = [], {}
for rid, r in routes.items():
    key = (r['route_short_name'], r['route_type'])
    if key not in line_idx:
        line_idx[key] = len(lines)
        lines.append([r['route_short_name'], {'0': 'tram', '11': 'trolley'}.get(r['route_type'], 'bus'), '#' + (r['route_color'] or '6B6B6B'), '#' + (r['route_text_color'] or 'FFFFFF')])

# ---- spoje ----
trips = {t['trip_id']: t for t in rd('trips.txt')}
needed = set();
for t in trips.values():
    if any(t['service_id'] in a for a in act.values()): needed.add(t['trip_id'])
st_by_trip = collections.defaultdict(list)
with open(f'{src}/stop_times.txt', encoding='utf-8-sig') as f:
    for row in csv.DictReader(f):
        if row['trip_id'] in needed:
            st_by_trip[row['trip_id']].append((int(row['stop_sequence']), row['stop_id'], row['departure_time'] or row['arrival_time'], row['pickup_type'], row['drop_off_type']))

pats, pat_idx = [], {}
day_trips = {k: collections.defaultdict(list) for k in DAYS}
for tid in needed:
    seq = sorted(st_by_trip.get(tid, []))
    if len(seq) < 2: continue
    t = trips[tid]; r = routes[t['route_id']]
    li = line_idx[(r['route_short_name'], r['route_type'])]
    pl = tuple(plat_idx[x[1]] for x in seq)
    times = [tmin(x[2]) for x in seq]
    key = (li, t['trip_headsign'].strip(), pl)
    if key not in pat_idx:
        pat_idx[key] = len(pats); pats.append({'l': li, 'h': key[1], 's': list(pl), 'p': [], 'pi': {}})
    P = pats[pat_idx[key]]
    prof = tuple(x - times[0] for x in times)
    if prof not in P['pi']: P['pi'][prof] = len(P['p']); P['p'].append(list(prof))
    for k in DAYS:
        if t['service_id'] in act[k]: day_trips[k][pat_idx[key]].append((times[0], P['pi'][prof]))

data = {
    'v': 1, 'feed': f'DPB GTFS, platné {VALID[0]}–{VALID[1]}', 'valid': VALID,
    'dates': {k: d.strftime('%Y%m%d') for k, d in DAYS.items()},
    'areas': areas, 'plats': plats, 'lines': lines,
    'pats': [[P['l'], P['h'], P['s'], P['p']] for P in pats],
    'days': {k: [sum(([d, p] for d, p in sorted(day_trips[k].get(i, []))), []) for i in range(len(pats))] for k in DAYS}
}
json.dump(data, open(out, 'w', encoding='utf-8'), ensure_ascii=False, separators=(',', ':'))
print('valid', VALID, 'days', {k: str(d) for k, d in DAYS.items()}, 'areas', len(areas), 'plats', len(plats), 'lines', len(lines), 'patterns', len(pats),
      'trips', {k: sum(len(v) for v in day_trips[k].values()) for k in DAYS}, 'profiles', sum(len(P['p']) for P in pats))
