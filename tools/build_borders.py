"""Gera borders.json: territórios FORA da zona 'roam like at home' recortados
a uma faixa de ~60 km em volta da zona (UE + IS/NO/LI), simplificados."""
import json, sys
from shapely.geometry import shape, mapping, Polygon, MultiPolygon
from shapely.ops import unary_union

src, out = sys.argv[1], sys.argv[2]
fc = json.load(open(src))

ZONE_IDS = {'040','056','100','191','196','203','208','233','246','250','276','300','348','372',
            '380','428','440','442','470','528','616','620','642','703','705','724','752',
            '352','578','438','248','663'}
ZONE_NAMES = {'Dhekelia','Akrotiri','Cyprus U.N. Buffer Zone'}  # rede cipriota

# numérico/nome -> (ISO2, nome PT)
INFO = {
 '756':('CH','Suíça'),'826':('GB','Reino Unido'),'292':('GI','Gibraltar'),'020':('AD','Andorra'),
 '492':('MC','Mónaco'),'674':('SM','São Marinho'),'336':('VA','Vaticano'),'008':('AL','Albânia'),
 '070':('BA','Bósnia e Herzegovina'),'499':('ME','Montenegro'),'807':('MK','Macedónia do Norte'),
 '688':('RS','Sérvia'),'Kosovo':('XK','Kosovo'),'792':('TR','Turquia'),'804':('UA','Ucrânia'),
 '498':('MD','Moldávia'),'112':('BY','Bielorrússia'),'643':('RU','Rússia'),'504':('MA','Marrocos'),
 'N. Cyprus':('CY-N','Chipre do Norte'),'832':('JE','Jersey'),'831':('GG','Guernsey'),
 '833':('IM','Ilha de Man'),'234':('FO','Ilhas Faroé'),'304':('GL','Gronelândia'),
 '534':('SX','Sint Maarten'),'076':('BR','Brasil'),'740':('SR','Suriname'),'174':('KM','Comores'),
 '788':('TN','Tunísia'),'434':('LY','Líbia'),'012':('DZ','Argélia'),'268':('GE','Geórgia'),
 '051':('AM','Arménia'),'760':('SY','Síria'),'422':('LB','Líbano'),'818':('EG','Egito'),
 '744':('SJ','Svalbard'),'480':('MU','Maurícia'),'450':('MG','Madagáscar'),'028':('AG','Antígua e Barbuda'),
 '212':('DM','Domínica'),'662':('LC','Santa Lúcia'),'652':('BL','São Bartolomeu'),'660':('AI','Anguila'),
 '659':('KN','São Cristóvão e Neves'),'500':('MS','Monserrate'),
}

zone, others = [], []
for f in fc['features']:
    fid, name = f.get('id'), f['properties'].get('name')
    g = shape(f['geometry']).buffer(0)
    if fid in ZONE_IDS or name in ZONE_NAMES:
        zone.append(g)
    else:
        others.append((fid, name, g))

zone_u = unary_union(zone)
band = zone_u.buffer(0.6)  # ~60 km de faixa

result, missing = [], []
for fid, name, g in others:
    clip = g.intersection(band)
    if clip.is_empty:
        continue
    minx,miny,maxx,maxy = clip.bounds
    tol = min(0.001, max(maxx-minx, maxy-miny)/30)
    clip = clip.simplify(tol, preserve_topology=True)  # ~100 m (menos p/ microestados)
    key = fid if fid in INFO else name
    if key not in INFO:
        missing.append((fid, name)); continue
    iso, pt = INFO[key]
    polys = [clip] if isinstance(clip, Polygon) else [p for p in getattr(clip, 'geoms', []) if isinstance(p, Polygon)]
    rings = []
    for p in polys:
        if p.area < 1e-8: continue
        r = [round(c, 5) for xy in p.exterior.coords for c in xy]
        holes = [[round(c, 5) for xy in h.coords for c in xy] for h in p.interiors]
        rings.append({'o': r, 'h': holes})
    if rings:
        result.append({'code': iso, 'name': pt, 'polys': rings})

json.dump({'source': 'Natural Earth 1:10m (world-atlas 2.0.2)', 'countries': sorted(result, key=lambda c: c['code'])},
          open(out, 'w'), separators=(',', ':'), ensure_ascii=False)
print('countries:', len(result), [c['code'] for c in sorted(result, key=lambda c: c['code'])])
print('missing:', missing)
