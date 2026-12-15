// Serves the Settings page (via Clay). Commands themselves are handled by the
// Android companion app, which receives the watch's messages alongside this
// script.

var Clay = require('@rebble/clay');
var clayConfig = require('./config');
var messageKeys = require('message_keys');

// Runs inside the Settings page. Each "Move up" button swaps its quick command
// with the one above, so the list can be reordered without retyping. Clay
// passes only this function's text to the page, so it must not use anything
// defined outside it.
function customClay() {
  var clayConfig = this;

  clayConfig.on(clayConfig.EVENTS.AFTER_BUILD, function () {
    [2, 3, 4, 5, 6].forEach(function (slot) {
      clayConfig.getItemById('QUICK_UP_' + slot).on('click', function () {
        var above = clayConfig.getItemByMessageKey('QUICK_' + (slot - 1));
        var here = clayConfig.getItemByMessageKey('QUICK_' + slot);
        var text = above.get();
        above.set(here.get());
        here.set(text);
      });
    });
  });
}

// Must match QUICK_SIZE in src/c/main.c, less one byte for the terminator.
var QUICK_MAX_BYTES = 191;

// The longest start of the text that fits in maxBytes of UTF-8, cut between
// characters.
function fitBytes(text, maxBytes) {
  var bytes = 0;
  var end = 0;
  while (end < text.length) {
    var code = text.charCodeAt(end);
    // A surrogate pair is one character of four bytes.
    var pair = code >= 0xD800 && code <= 0xDBFF && end + 1 < text.length;
    var size = pair ? 4 : code < 0x80 ? 1 : code < 0x800 ? 2 : 3;
    if (bytes + size > maxBytes) {
      break;
    }
    bytes += size;
    end += pair ? 2 : 1;
  }
  return text.substring(0, end);
}

// Clay's own handling is replaced so the quick commands can be checked
// before they are sent: the watch's message buffer holds every setting at
// once, so each one must fit its slot.
var clay = new Clay(clayConfig, customClay, { autoHandleEvents: false });

Pebble.addEventListener('showConfiguration', function () {
  Pebble.openURL(clay.generateUrl());
});

Pebble.addEventListener('webviewclosed', function (event) {
  if (!event || !event.response) {
    return;
  }
  var settings = clay.getSettings(event.response);
  [1, 2, 3, 4, 5, 6].forEach(function (slot) {
    var key = messageKeys['QUICK_' + slot];
    if (typeof settings[key] === 'string') {
      settings[key] = fitBytes(settings[key], QUICK_MAX_BYTES);
    }
  });
  Pebble.sendAppMessage(settings, null, function () {
    console.log('Could not send the settings to the watch');
  });
});
