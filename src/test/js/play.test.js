const { test } = require('node:test');
const assert = require('node:assert/strict');
const { playPage, open } = require('./harness');

const idle = { name: 'Anna', score: 0, inputKey: 'buzzer', inputData: null, inputOpen: false, lockedOut: false, submitted: false, position: null, value: null };

function play(respond) {
    const page = open(playPage(['buzzer', 'text', 'sort']), { url: 'http://localhost/play', respond });
    page.state = state => page.stream().emit('state', { ...idle, ...state });
    page.status = () => page.text('#status');
    page.shownInputs = () => page.visible('[data-input]').map(section => section.dataset.input);
    page.buttons = () => page.visible('[data-input="sort"] button').map(button => button.textContent);
    page.press = text => page.visible('button').find(button => button.textContent === text).click();
    return page;
}

test('only the input of the current question is shown, with its status or the waiting text', () => {
    const page = play();
    assert.equal(page.stream().url, '/play/events');

    page.state({ score: 150 });
    assert.deepEqual(page.shownInputs(), ['buzzer']);
    assert.equal(page.status(), 'Warte auf die nächste Frage');
    assert.equal(page.text('#score'), '150 Punkte');

    page.state({ inputKey: 'text', inputOpen: true });
    assert.deepEqual(page.shownInputs(), ['text']);
    assert.equal(page.status(), 'Antwort eintippen und abschicken');
});

test('the buzzer sends a submission without value and shows the position', async () => {
    const page = play(() => ({ ...idle, inputOpen: true, submitted: true, position: 2 }));
    page.state({ inputOpen: true });
    const buzzer = page.document.querySelector('.buzzer');
    assert.equal(buzzer.disabled, false);

    buzzer.click();
    await page.settle();

    assert.deepEqual(page.requests, [{ url: '/play/submit', method: 'POST', body: null }]);
    assert.equal(buzzer.textContent, '2');
    assert.equal(buzzer.disabled, true);
    assert.equal(page.status(), 'Gebuzzert! Du warst Nr. 2.');
});

test('the text input sends only non-empty answers and is cleared for the next question', async () => {
    const page = play(() => ({ ...idle, inputKey: 'text', inputOpen: true, submitted: true, position: 1, value: 'Paris' }));
    const field = page.document.querySelector('.text-entry-field');
    const form = page.document.querySelector('.text-entry');
    page.state({ inputKey: 'text', inputOpen: true });

    field.value = '   ';
    form.requestSubmit();
    assert.equal(page.requests.length, 0);

    field.value = 'Paris';
    form.requestSubmit();
    await page.settle();
    assert.equal(page.requests[0].body, 'value=Paris');
    assert.equal(field.disabled, true);
    assert.equal(page.status(), 'Antwort abgeschickt');

    page.state({ inputKey: 'text', inputOpen: false, submitted: true, value: 'Paris' });
    page.state({ inputKey: 'text', inputOpen: true });
    assert.equal(field.value, '');
    assert.equal(field.disabled, false);
});

const sorting = (remaining, placed, extra = {}) => ({
    inputKey: 'sort',
    inputOpen: true,
    inputData: { remaining, placed, finished: false },
    ...extra,
});

test('sorting walks through value, side and reference and sends them together', async () => {
    const page = play(() => ({ ...idle, ...sorting(['3', '20'], ['5', '7', '11']) }));
    page.state(sorting(['7', '3', '20'], ['5', '11']));
    assert.deepEqual(page.buttons(), ['7', '3', '20']);
    assert.equal(page.status(), 'Wähle einen Wert zum Einsortieren');

    page.press('7');
    assert.equal(page.status(), '„7“ links oder rechts einsortieren?');
    page.press('Zurück');
    assert.deepEqual(page.buttons(), ['7', '3', '20']);

    page.press('7');
    page.press('← Links von …');
    assert.equal(page.status(), '„7“ links von welchem Wert?');
    assert.deepEqual(page.buttons(), ['5', '11', 'Zurück']);
    page.press('Zurück');
    assert.equal(page.status(), '„7“ links oder rechts einsortieren?');

    page.press('← Links von …');
    page.press('11');
    await page.settle();

    assert.deepEqual(page.requests.map(request => request.body), ['item=7&side=left&reference=11']);
    assert.deepEqual(page.buttons(), ['3', '20']);
});

test('a value placed by someone else meanwhile is deselected', () => {
    const page = play();
    page.state(sorting(['7', '3'], ['5']));
    page.press('7');

    page.state(sorting(['3'], ['5', '7']));

    assert.deepEqual(page.buttons(), ['3']);
    assert.equal(page.status(), 'Wähle einen Wert zum Einsortieren');
});

test('a participant who placed a value wrong is out for the rest of the question', async () => {
    const page = play(() => ({ ...idle, ...sorting(['7', '3'], ['5', '11']), lockedOut: true }));
    page.state(sorting(['7', '3'], ['5', '11']));

    page.press('7');
    page.press('Rechts von … →');
    page.press('11');
    await page.settle();

    assert.equal(page.status(), 'Falsch einsortiert – bei dieser Frage bist du raus');
    assert.deepEqual(page.buttons(), []);
    page.state(sorting(['3'], ['5', '7', '11'], { lockedOut: true }));
    assert.deepEqual(page.buttons(), []);
});

test('a sort round finished by everyone together says so', () => {
    const page = play();
    page.state(sorting([], ['1', '3', '5'], { inputOpen: false, inputData: { remaining: [], placed: ['1', '3', '5'], finished: true } }));

    assert.equal(page.status(), 'Alles einsortiert!');
    assert.deepEqual(page.buttons(), []);
});

test('when the quiz ends, every input is disabled and a link to join again is shown', async () => {
    const page = play(() => null);
    page.state({ inputOpen: true });

    page.stream().emit('ended');

    assert.ok([...page.document.querySelectorAll('[data-input] button, [data-input] input')].every(element => element.disabled));
    assert.match(page.status(), /^Das Quiz wurde beendet\. Neu beitreten$/);
    assert.equal(page.document.querySelector('#status a').getAttribute('href'), '/join');
});

test('a rejected request counts as the quiz being gone', async () => {
    const page = play(() => null);
    page.state({ inputOpen: true });

    page.document.querySelector('.buzzer').click();
    await page.settle();

    assert.match(page.status(), /^Das Quiz ist nicht mehr verfügbar\./);
});
