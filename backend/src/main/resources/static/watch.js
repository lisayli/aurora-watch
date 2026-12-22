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
  title.textContent = incoming ? 'Möjlig ankomst till jorden ' + date(cme.arrival) + ' · observerat ' + date(cme.observed) : 'Observerat ' + date(cme.observed);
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
// Approximate solar elevation in degrees, including twilight at high latitudes.
function sunHeight(lat, lon, now) {
  const rad = Math.PI / 180;
  const days = now / 86400000 - 10957.5; // Days since J2000 noon UTC
  const anomaly = (357.529 + 0.98560028 * days) * rad;
  const ecliptic = (280.459 + 0.98564736 * days + 1.915 * Math.sin(anomaly)
      + 0.020 * Math.sin(2 * anomaly)) * rad;
  const tilt = 23.439 * rad;
  const declination = Math.asin(Math.sin(tilt) * Math.sin(ecliptic));
  const ascension = Math.atan2(Math.cos(tilt) * Math.sin(ecliptic), Math.cos(ecliptic));
  const hour = (280.46061837 + 360.98564736629 * days + lon) * rad - ascension;
  return Math.asin(Math.sin(lat * rad) * Math.sin(declination)
      + Math.cos(lat * rad) * Math.cos(declination) * Math.cos(hour)) / rad;
}

function visibility(signal, clouds, sun) {
  if (sun >= -0.83) return 'Dagsljus nu';
  if (clouds >= 85) return 'Mycket moln begränsar sikten';
  if (signal < 10) return 'Svag signal över platsen';
  if (sun > -12) return 'Skymningsljus begränsar sikten';
  if (clouds >= 50) return 'Möjligt i molnluckor';
  return signal >= 30 ? 'Goda förutsättningar' : 'Möjligt att se norrsken';
}

async function weather() {
  const current = ++request;
  const [lat, lon] = point;
  const query = '?lat=' + lat + '&lon=' + lon;
  show('visibility','Hämtar lokal prognos…');
  show('oval','');
  show('cloud','');
  const [w, model] = await Promise.all(['weather','oval'].map(
    path => read('/api/mobile/' + path + query).catch(() => null)));
  if (current !== request) return; // A newer map click wins.

  const sun = sunHeight(lat, lon, Date.now());
  const light = sun >= -0.83 ? 'Dagsljus' : sun > -12 ? 'Gryning eller skymning' : 'Mörkt';
  const clouds = w?.cloud_cover;
  const validWeather = Number.isFinite(clouds) && clouds >= 0 && clouds <= 100
      && Math.abs(Date.now() - Date.parse(w.time + 'Z')) <= 3600000;
  show('cloud', light + ' nu · ' + (validWeather ? clouds + ' % molntäcke' : 'Aktuellt väder saknas'));

  const signal = model?.intensity;
  const validModel = Number.isFinite(signal) && signal >= 0 && signal <= 100;
  const strength = signal >= 30 ? 'Stark' : signal >= 10 ? 'Måttlig' : 'Svag';
  show('oval', validModel ? strength + ' signal (' + signal + '/100) · prognos för '
      + date(model.forecast) : 'Aktuell norrskensmodell saknas');
  show('visibility', validModel && validWeather
      ? visibility(signal, clouds, sun) : 'Underlag saknas för bedömning');
}

function select(lat, lon) {
  show('gpsMessage','');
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
  const fail = () => show('gpsMessage','GPS kräver HTTPS och platsbehörighet. Välj en punkt på kartan.');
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

// Refresh when returning to a sleeping phone as well as during active use.
let lastUpdate = Date.now();
function updateIfDue() {
  if (!document.hidden && Date.now() - lastUpdate >= 300000) {
    lastUpdate = Date.now();
    weather();
  }
}
setInterval(updateIfDue, 30000);
document.addEventListener('visibilitychange', updateIfDue);
