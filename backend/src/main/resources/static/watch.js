const byId = id => document.getElementById(id);
const show = (id, value) => byId(id).textContent = value;
const date = value => new Date(value).toLocaleString('sv-SE', {
  timeZone: 'Europe/Stockholm', month:'short', day:'numeric', hour:'2-digit', minute:'2-digit'
});
async function read(path) {
  const response = await fetch(path, {signal: AbortSignal.timeout(16000)});
  if (!response.ok) throw Error(response.status);
  return response.json();
}

async function activity() {
  show('values', '');
  show('stamp', '');
  show('activity', 'Hämtar mätvärden…');
  try {
    const data = await read('/api/aurora/predic');
    const level = {High:'Hög', Middle:'Måttlig', Low:'Låg'}[data.analysis.split(' ')[0]];
    if (!level) throw Error();
    show('activity', level + ' aktivitet');
    show('stamp', 'Global bedömning · hämtad ' + date(Date.now()));
    for (const [label, value, unit] of [['Kp',data.kpIndex,''],['Bz',data.imfBz,'nT'],
        ['Solvind',data.solarWindSpeed,'km/s'],['Dst',data.dst,'nT']]) {
      const tile = document.createElement('span');
      tile.textContent = label;
      const number = document.createElement('strong');
      number.textContent = Number.isFinite(value) ? +value.toFixed(1) + ' ' + unit : '–';
      tile.append(number);
      byId('values').append(tile);
    }
  } catch { show('activity','Rymdväder saknas just nu'); }
}

function eventCard(cme, incoming) {
  const card = document.createElement('article');
  const title = document.createElement('b');
  title.textContent = incoming ? 'Möjlig ankomst ' + date(cme.arrival) : 'Observerat ' + date(cme.observed);
  const info = document.createElement('p');
  const angle = n => n == null ? '–' : n + '°';
  info.textContent = (cme.speed ?? '–') + ' km/s · longitud ' + angle(cme.longitude)
      + ' · latitud ' + angle(cme.latitude) + ' · halvvinkel ' + angle(cme.halfAngle);
  if (incoming && cme.glancing) info.textContent += ' · snuddträff';
  if (incoming && cme.minor) info.textContent += ' · mindre påverkan';
  card.append(title, info);
  return card;
}

async function forecasts() {
  show('recent','');
  show('arrivals','Hämtar prognos…');
  try {
    const events = await read('/api/mobile/cmes');
    const upcoming = events.filter(e => Date.parse(e.arrival) > Date.now())
      .sort((a,b) => Date.parse(a.arrival) - Date.parse(b.arrival));
    show('arrivals', upcoming.length ? '' : 'Inga kommande jordträffar med beräknad tid i underlaget.');
    upcoming.forEach(e => byId('arrivals').append(eventCard(e,true)));
    events.slice(0,5).forEach(e => byId('recent').append(eventCard(e,false)));
  } catch { show('arrivals','NASA-data saknas just nu. Försök igen senare.'); }
}

let point = [65.58,22.15], map, marker, request = 0;
async function weather() {
  const current = ++request;
  show('cloud','Hämtar lokalt väder…');
  try {
    const w = await read('/api/mobile/weather?lat=' + point[0] + '&lon=' + point[1]);
    if (current !== request) return;
    if (!Number.isFinite(w.cloud_cover)) throw Error();
    show('cloud', w.cloud_cover + ' % molntäcke · ' + (w.is_day ? 'Dagsljus' : 'Solen under horisonten'));
  } catch { if (current === request) show('cloud','Väderdata saknas just nu.'); }
}

function select(lat, lon) {
  point = [+lat.toFixed(2), +lon.toFixed(2)];
  show('place', point.join('°, ') + '°');
  marker?.setLatLng(point);
  map?.panTo(point);
  weather();
}

if (window.L) {
  show('map','');
  map = L.map('map').setView(point, 8);
  L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
    attribution:'© <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>',maxZoom:19
  }).addTo(map);
  marker = L.circleMarker(point,{color:'#093443',fillColor:'#29efb4',fillOpacity:1}).addTo(map);
  map.on('click', e => select(e.latlng.lat,e.latlng.wrap().lng));
} else show('map','Kartan kunde inte laddas.');

byId('gps').onclick = () => {
  const fail = () => show('cloud','GPS kräver HTTPS och platsbehörighet. Välj en punkt på kartan.');
  if (!navigator.geolocation) return fail();
  navigator.geolocation.getCurrentPosition(p => select(p.coords.latitude,p.coords.longitude),fail,{timeout:10000});
};
async function refresh() {
  byId('refresh').disabled = true;
  await Promise.allSettled([activity(),forecasts(),weather()]);
  byId('refresh').disabled = false;
}
byId('refresh').onclick = refresh;
refresh();
