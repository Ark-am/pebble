// Serves the settings page (via Clay) and fetches the current weather for the
// phone's location from Open-Meteo, which needs no API key. The watch gets the
// temperature in the chosen unit and a two-letter condition for its LCD.

var Clay = require('@rebble/clay');
var clayConfig = require('./config');
var customClay = require('./custom-clay');

// Clay shows the settings page and sends the chosen values to the watch.
new Clay(clayConfig, customClay);

var LOCATION_OPTIONS = { timeout: 15000, maximumAge: 10 * 60 * 1000 };

// WMO weather interpretation codes, as used by Open-Meteo, as two letters the
// LCD can show.
function conditionLetters(code) {
  if (code === 0) return 'CL';
  if (code <= 2) return 'PC';
  if (code === 3) return 'CD';
  if (code === 45 || code === 48) return 'FG';
  if (code >= 51 && code <= 57) return 'DZ';
  if (code >= 61 && code <= 67) return 'RA';
  if (code >= 71 && code <= 77) return 'SN';
  if (code >= 80 && code <= 82) return 'SH';
  if (code === 85 || code === 86) return 'SN';
  if (code >= 95) return 'TS';
  return '--';
}

function savedSettings() {
  try {
    return JSON.parse(localStorage.getItem('clay-settings')) || {};
  } catch (error) {
    return {};
  }
}

// Whether the weather shows anywhere: in the top row, alone or in turn with
// the others (values 1 and 4), or in place of the model name or a bottom word
// (value 1); see src/pkjs/config.js.
function weatherShown() {
  var settings = savedSettings();
  var row = String(settings.TOP_ROW);
  return row === '1' || row === '4' ||
    ['MODEL_WIDGET', 'BOTTOM_LEFT', 'BOTTOM_RIGHT'].some(function (key) {
      return String(settings[key]) === '1';
    });
}

function sendWeather(position) {
  // Two decimals (about 1 km) is as fine as the forecast grid, so the exact position never leaves the phone.
  var url = 'https://api.open-meteo.com/v1/forecast' +
    '?latitude=' + position.coords.latitude.toFixed(2) +
    '&longitude=' + position.coords.longitude.toFixed(2) +
    '&current=temperature_2m,weather_code' +
    (savedSettings().TEMPERATURE_UNIT === 'F' ? '&temperature_unit=fahrenheit' : '');

  var request = new XMLHttpRequest();
  request.onload = function () {
    if (request.status !== 200) {
      console.log('Weather request failed: HTTP ' + request.status);
      return;
    }
    var current = JSON.parse(request.responseText).current;
    Pebble.sendAppMessage({
      TEMPERATURE: Math.round(current.temperature_2m),
      CONDITION: conditionLetters(current.weather_code)
    }, null, function () {
      console.log('Could not send weather to the watch');
    });
  };
  request.onerror = function () {
    console.log('Weather request failed');
  };
  request.open('GET', url);
  request.send();
}

function fetchWeather() {
  navigator.geolocation.getCurrentPosition(sendWeather, function (error) {
    console.log('Location unavailable: ' + error.message);
  }, LOCATION_OPTIONS);
}

// Only ask for the location while the weather is shown.
function fetchWeatherIfShown() {
  if (weatherShown()) {
    fetchWeather();
  }
}

Pebble.addEventListener('ready', fetchWeatherIfShown);

// Runs after Clay has saved the settings, so showing the weather or a new
// temperature unit applies straight away.
Pebble.addEventListener('webviewclosed', function (event) {
  if (event && event.response) {
    fetchWeatherIfShown();
  }
});

Pebble.addEventListener('appmessage', function (event) {
  if ('REQUEST_WEATHER' in event.payload) {
    fetchWeather();
  }
});
