// Settings page, rendered on the phone by Clay. Each messageKey matches one in
// package.json; the watch reads them in read_settings() in src/c/main.c.

// Values match the SlotKind enum on the watch.
var SLOT_OPTIONS = [
  { label: 'Weather', value: '1' },
  { label: 'Date', value: '2' },
  { label: 'Battery and alerts', value: '3' },
  { label: 'Health (tap the watch to cycle)', value: '4' },
  { label: 'Nothing', value: '0' }
];

// Font styles; values match the styles in src/c/font_styles.h.
var FONT_OPTIONS = [
  { label: 'Default (the face\'s own fonts)', value: '0' },
  { label: 'Serif (IBM Plex Serif)', value: '1' },
  { label: 'Rounded (Varela Round)', value: '2' },
  { label: 'Mono (DM Mono)', value: '3' }
];

var ROTATION_OPTIONS = [{ label: 'Not turned', value: '0' }];
for (var right = 5; right <= 180; right += 5) {
  ROTATION_OPTIONS.push({ label: right + '° clockwise', value: String(right) });
}
for (var left = 5; left < 180; left += 5) {
  ROTATION_OPTIONS.push({ label: left + '° anticlockwise', value: String(-left) });
}

module.exports = [
  {
    type: 'heading',
    defaultValue: 'Meridian'
  },
  {
    type: 'section',
    items: [
      {
        type: 'heading',
        defaultValue: 'Appearance'
      },
      {
        type: 'select',
        messageKey: 'THEME',
        label: 'Background',
        defaultValue: '0',
        options: [
          { label: 'Dark', value: '0' },
          { label: 'Light', value: '1' }
        ]
      },
      {
        type: 'select',
        messageKey: 'ACCENT_COLOR',
        label: 'Accent colour',
        description: 'Used for the date, the 12 o\'clock marker and the second hand. ' +
          '"None" makes them match the rest of the face: white on a dark background, ' +
          'black on a light one. Colour watches only.',
        defaultValue: '16755200',
        options: [
          { label: 'None', value: '-1' },
          { label: 'Amber', value: '16755200' },
          { label: 'Orange', value: '16733440' },
          { label: 'Red', value: '16711680' },
          { label: 'Rose', value: '16711765' },
          { label: 'Violet', value: '11163135' },
          { label: 'Blue', value: '43775' },
          { label: 'Teal', value: '43690' },
          { label: 'Green', value: '43520' }
        ]
      },
      {
        type: 'select',
        messageKey: 'INFO_FONT',
        label: 'Information font',
        description: 'For the weather, date, battery and health information.',
        defaultValue: '0',
        options: FONT_OPTIONS
      },
      {
        type: 'select',
        messageKey: 'HAND_STYLE',
        label: 'Hour and minute hands',
        defaultValue: '0',
        options: [
          { label: 'Tapered: slim points from the centre', value: '0' },
          { label: 'Dauphine: faceted, half light and half dark', value: '1' },
          { label: 'Leaf: slender curves that swell in the middle', value: '2' },
          { label: 'Baton: slim straight bars with an inlay', value: '3' },
          { label: 'Breguet: fine needles with an open ring', value: '4' }
        ]
      },
      {
        type: 'select',
        messageKey: 'HOUR_NUMBERS',
        label: 'Hour numbers',
        defaultValue: '0',
        // Values are the step between the numbers.
        options: [
          { label: 'None', value: '0' },
          { label: 'All', value: '1' },
          { label: 'Every 2: 2, 4, 6, 8, 10, 12', value: '2' },
          { label: 'Every 3: 3, 6, 9, 12', value: '3' }
        ]
      },
      {
        type: 'toggle',
        messageKey: 'QUARTER_NUMBERS',
        label: 'Show 12, 3, 6 and 9',
        description: 'Whether the hour numbers include these four, so keep it on for ' +
          '"Every 3". Information beside them moves in a little to make room.',
        defaultValue: true
      },
      {
        type: 'select',
        messageKey: 'NUMBER_FONT',
        label: 'Hour number font',
        defaultValue: '0',
        options: FONT_OPTIONS
      },
      {
        type: 'select',
        messageKey: 'NUMBER_SIZE',
        label: 'Hour number size',
        description: 'On smaller watches, Large may leave no room for the name on the dial.',
        defaultValue: '1',
        options: [
          { label: 'Small', value: '0' },
          { label: 'Medium', value: '1' },
          { label: 'Large', value: '2' }
        ]
      },
      {
        type: 'toggle',
        messageKey: 'MINUTE_TICKS',
        label: 'Show minute lines',
        description: 'The small lines between the hour marks.',
        defaultValue: true
      },
      {
        type: 'select',
        messageKey: 'SECOND_HAND',
        label: 'Second hand',
        description: '"For a minute" starts when you tap the watch or flick your wrist, and ' +
          'when the face opens. "Always" uses the most battery.',
        defaultValue: '0',
        options: [
          { label: 'Never', value: '0' },
          { label: 'For a minute', value: '2' },
          { label: 'Always', value: '1' }
        ]
      },
      {
        type: 'toggle',
        messageKey: 'SHINE',
        label: 'Shine',
        description: 'Light runs round the rim and catches the hour marks and the hands ' +
          'as you turn your wrist. Uses more battery, mostly while the watch is moving.',
        defaultValue: false,
        capabilities: ['COLOR']
      },
      {
        type: 'input',
        messageKey: 'DIAL_NAME',
        label: 'Name on the dial',
        description: 'Shown below the 12 o\'clock marker. Leave empty to show no name.',
        defaultValue: 'PEBBLE',
        attributes: {
          maxlength: 20
        }
      },
      {
        type: 'select',
        messageKey: 'NAME_SIZE',
        label: 'Name size',
        description: 'The name uses the information font. Where a size does not fit, ' +
          'a smaller one is used, or the name is left out.',
        defaultValue: '0',
        options: [
          { label: 'Small', value: '0' },
          { label: 'Medium', value: '1' },
          { label: 'Large', value: '2' }
        ]
      },
      {
        type: 'toggle',
        messageKey: 'NAME_BOLD',
        label: 'Bold name',
        defaultValue: false
      },
      {
        type: 'select',
        messageKey: 'ROTATION',
        label: 'Rotate the dial',
        description: 'Turns the whole face, for wearing the watch at an angle. The hands turn ' +
          'too, so if they seem to show the wrong time, choose "Not turned". Only works fully ' +
          'on the Pebble Round 2, where everything turns, the numbers and information ' +
          'included. On other watches, the text stays upright.',
        defaultValue: '0',
        options: ROTATION_OPTIONS
      }
    ]
  },
  {
    type: 'section',
    items: [
      {
        type: 'heading',
        defaultValue: 'Information'
      },
      {
        type: 'text',
        defaultValue: 'Choose what appears at each position on the dial.'
      },
      {
        type: 'select',
        messageKey: 'INFO_LAYOUT',
        label: 'Positions',
        description: 'On smaller watches, or with large hour numbers, the information may ' +
          'take the place of the 10, 2, 4 and 8.',
        defaultValue: '0',
        options: [
          { label: '12, 3, 6 and 9 o\'clock', value: '0' },
          { label: '10, 2, 4 and 8 o\'clock', value: '1' }
        ]
      },
      {
        type: 'select',
        messageKey: 'SLOT_TOP',
        label: '12 o\'clock (or 10)',
        defaultValue: '1',
        options: SLOT_OPTIONS
      },
      {
        type: 'select',
        messageKey: 'SLOT_RIGHT',
        label: '3 o\'clock (or 2)',
        defaultValue: '2',
        options: SLOT_OPTIONS
      },
      {
        type: 'select',
        messageKey: 'SLOT_BOTTOM',
        label: '6 o\'clock (or 4)',
        defaultValue: '4',
        options: SLOT_OPTIONS
      },
      {
        type: 'select',
        messageKey: 'SLOT_LEFT',
        label: '9 o\'clock (or 8)',
        defaultValue: '3',
        options: SLOT_OPTIONS
      }
    ]
  },
  {
    type: 'section',
    items: [
      {
        type: 'heading',
        defaultValue: 'Weather and alerts'
      },
      {
        type: 'select',
        messageKey: 'TEMPERATURE_UNIT',
        label: 'Temperature',
        defaultValue: 'C',
        options: [
          { label: 'Celsius (°C)', value: 'C' },
          { label: 'Fahrenheit (°F)', value: 'F' }
        ]
      },
      {
        type: 'toggle',
        messageKey: 'DISCONNECT_VIBE',
        label: 'Vibrate when the phone disconnects',
        description: 'Never vibrates during Quiet Time.',
        defaultValue: true
      }
    ]
  },
  {
    type: 'submit',
    defaultValue: 'Save'
  }
];
