# Espelho exato do algoritmo de BorderIndex.kt para validar com pontos reais
import json, math, sys
data = json.load(open(sys.argv[1]))
polys = []
for c in data['countries']:
    for p in c['polys']:
        o = p['o']; xs = o[0::2]; ys = o[1::2]
        polys.append((c['code'], c['name'], o, p['h'], min(xs), min(ys), max(xs), max(ys)))
def ring_contains(r, x, y):
    n = len(r)//2; inside = False; j = n-1
    for i in range(n):
        xi, yi, xj, yj = r[2*i], r[2*i+1], r[2*j], r[2*j+1]
        if (yi > y) != (yj > y) and x < (xj-xi)*(y-yi)/(yj-yi)+xi: inside = not inside
        j = i
    return inside
def ring_dist2(r, x, y, kx, ky):
    best = float('inf')
    for i in range(len(r)//2 - 1):
        ax=(r[2*i]-x)*kx; ay=(r[2*i+1]-y)*ky; bx=(r[2*i+2]-x)*kx; by=(r[2*i+3]-y)*ky
        dx=bx-ax; dy=by-ay; l2=dx*dx+dy*dy
        t = 0 if l2 == 0 else max(0, min(1, -(ax*dx+ay*dy)/l2))
        px=ax+t*dx; py=ay+t*dy; best=min(best, px*px+py*py)
    return best
def nearest(lat, lon):
    ky = 111.195; kx = 111.195*math.cos(math.radians(lat)); best=None; bestD=float('inf')
    for code,name,o,h,mnx,mny,mxx,mxy in polys:
        dx = mnx-lon if lon<mnx else (lon-mxx if lon>mxx else 0)
        dy = mny-lat if lat<mny else (lat-mxy if lat>mxy else 0)
        if math.hypot(dx*kx, dy*ky) >= bestD: continue
        if ring_contains(o, lon, lat) and not any(ring_contains(x, lon, lat) for x in h):
            return (code, 0.0, True)
        d = math.sqrt(min([ring_dist2(o, lon, lat, kx, ky)] + [ring_dist2(x, lon, lat, kx, ky) for x in h]))
        if d < bestD: bestD=d; best=(code, round(d,2), False)
    return best
for label, lat, lon in [('Santo Tirso',41.343,-8.477),('La Línea',36.165,-5.347),('Genebra',46.204,6.143),
    ('Annemasse',46.193,6.234),('Kos',36.893,27.288),('Narva',59.377,28.19),('Basileia DE (Weil)',47.594,7.62),
    ('Ceuta',35.889,-5.32),('Andorra-a-Velha',42.507,1.521),('Mónaco',43.738,7.424),('Valença PT',42.03,-8.64),
    ('Dover (GB)',51.127,1.31),('Calais',50.95,1.85),('Rimini',44.06,12.57)]:
    print(f'{label:20s}', nearest(lat, lon))
