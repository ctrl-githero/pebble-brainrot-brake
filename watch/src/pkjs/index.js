// Brainrot Brake pkjs — polls companion brake_status, forwards unlock.
var PORT = 18766; // independent Brainrot Brake companion (ScrollPad=18765)

function send(dict) {
  Pebble.sendAppMessage(dict, function(){}, function(e){
    console.log('send failed: ' + JSON.stringify(e));
  });
}

function parse(body, key) {
  var m = body.match(new RegExp(key + '=(-?\\d+)'));
  return m ? parseInt(m[1], 10) : 0;
}

function fetchStatus(statusOverride) {
  var xhr = new XMLHttpRequest();
  xhr.open('GET', 'http://127.0.0.1:' + PORT + '/cmd?c=brake_status', true);
  xhr.timeout = 3000;
  xhr.onload = function() {
    var body = (xhr.responseText || '').trim();
    if (xhr.status === 200 && body.indexOf('OK') === 0) {
      send({ TodayMin: parse(body, 'todayMin'), Swipes: parse(body, 'swipes'),
             Budget: parse(body, 'budget'), Session: parse(body, 'session'),
             Locked: parse(body, 'locked'), Threshold: parse(body, 'threshold'),
             Bibi: parse(body, 'bibi'),
             VibeMode: body.indexOf('vibe=') >= 0 ? parse(body, 'vibe') : 2,
             Status: statusOverride || 'OK' });
    } else {
      send({ Status: 'ERR ' + (body || ('HTTP ' + xhr.status)) });
    }
  };
  xhr.onerror = function() { send({ Status: 'ERR companion unreachable' }); };
  xhr.ontimeout = function() { send({ Status: 'ERR companion timeout' }); };
  xhr.send();
}

function unlock() {
  var xhr = new XMLHttpRequest();
  xhr.open('GET', 'http://127.0.0.1:' + PORT + '/cmd?c=brake_unlock', true);
  xhr.timeout = 3000;
  xhr.onload = function() {
    var body = (xhr.responseText || '').trim();
    if (body.indexOf('OK') === 0) {
      // Carry UNLOCKED into the status refresh so it stays on screen
      // until the next 10 s poll instead of flashing for 500 ms.
      var b = parse(body, 'budget');
      setTimeout(function() {
        fetchStatus('UNLOCKED +5' + (b ? ' -> ' + b + 'min' : ''));
      }, 300);
    } else {
      send({ Status: 'ERR ' + body });
    }
  };
  xhr.onerror = function() { send({ Status: 'ERR companion unreachable' }); };
  xhr.ontimeout = function() { send({ Status: 'ERR companion timeout' }); };
  xhr.send();
}

Pebble.addEventListener('ready', function() {
  console.log('Brainrot Brake pkjs ready');
  fetchStatus();
  setInterval(fetchStatus, 10000);
});

Pebble.addEventListener('appmessage', function(e) {
  var cmd = e.payload.Cmd;
  if (cmd === undefined) cmd = e.payload['10000'];
  if (cmd === 1) unlock();
  else fetchStatus();
});
