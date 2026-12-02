const { test } = require('node:test');
const assert = require('node:assert/strict');
const { fragment, hostPage, open } = require('./harness');

const path = '/board/1/category/1/question/1';
const state = { code: '123456', players: [{ name: 'Anna', score: 0 }], inputLabel: 'Buzzer', questionPath: path, inputData: null, inputOpen: true, submissions: [] };

function sortQuestion() {
    const content = fragment('questions/sort.html', { 'data-path': path, 'data-answer': `${path}/answer` });
    const page = open(hostPage(content), { url: `http://localhost${path}` });
    page.row = () => [...page.document.querySelectorAll('#sort-row .sort-item')]
        .map(item => item.textContent + (item.classList.contains('wrong') ? '!' : ''));
    page.sort = (data, extra = {}) => page.stream().emit('state', { ...state, inputLabel: 'Sortieren', inputData: data, ...extra });
    return page;
}

// Values ending with ! are wrong placements
const sortData = (row, extra = {}) => ({
    row: row.map(value => ({ value: value.replace('!', ''), wrong: value.endsWith('!') })),
    finished: false,
    mistakes: row.filter(value => value.endsWith('!')).map(value => value.replace('!', '')),
    ...extra,
});

test('a page opens one live stream however many fragments include the shared script', () => {
    const page = sortQuestion();

    assert.equal(page.streams.length, 1);
    assert.equal(page.stream().url, '/host/events');
});

test('the live panel shows whether input is open and who answered, and hides without participants', () => {
    const page = open(hostPage(''));
    const panel = page.document.getElementById('submission-panel');

    page.stream().emit('state', { ...state, players: [] });
    assert.equal(panel.hidden, true);

    page.stream().emit('state', { ...state, submissions: ['Ben', 'Anna'] });
    assert.equal(panel.hidden, false);
    assert.equal(page.text('#submission-status'), 'Buzzer offen');
    assert.deepEqual([...page.document.querySelectorAll('#submission-list li')].map(li => li.textContent), ['Ben', 'Anna']);

    page.stream().emit('state', { ...state, inputOpen: false });
    assert.equal(page.text('#submission-status'), 'Buzzer geschlossen');
});

test('the end of the quiz leads the host back to the start page', () => {
    const page = open(hostPage(''), { url: `http://localhost${path}` });

    page.stream().emit('ended');

    assert.equal(page.navigations.length, 1);
});

test('a sort question shows the start value and then every correct placement', () => {
    const page = sortQuestion();
    assert.deepEqual(page.row(), ['5']);

    page.sort(sortData(['5', '11']));
    page.sort(sortData(['1', '5', '11']));

    assert.deepEqual(page.row(), ['1', '5', '11']);
    assert.equal(page.navigations.length, 0);
});

test('a sort question ignores the live data of other questions', () => {
    const page = sortQuestion();

    page.sort(sortData(['x', 'y'], { finished: true }), { questionPath: '/board/1/category/2/question/1' });

    assert.deepEqual(page.row(), ['5']);
    assert.equal(page.navigations.length, 0);
});

test('wrong placements are shown in red where they were put and the round goes on', () => {
    const page = sortQuestion();

    page.sort(sortData(['5', '11', '7!']));

    assert.deepEqual(page.row(), ['5', '11', '7!']);
    assert.equal(page.navigations.length, 0);
});

test('a finished sort round switches to the answer page', () => {
    const page = sortQuestion();
    assert.equal(page.document.getElementById('sort-question').dataset.answer, `${path}/answer`);

    page.sort(sortData(['1', '5', '11'], { finished: true }));

    assert.equal(page.navigations.length, 1);
});

test('a lineup question reveals its entries one at a time', () => {
    const lineup = fragment('questions/lineup.html').replace('</p>', '</p><p class="hidden">Zwei</p>');
    const page = open(`<html><body>${lineup}</body></html>`);
    const entries = () => [...page.document.querySelectorAll('#strings p')].map(entry => entry.classList.contains('visible'));
    const reveal = page.document.getElementById('reveal-button');

    reveal.click();
    assert.deepEqual(entries(), [true, false]);
    reveal.click();
    reveal.click();
    assert.deepEqual(entries(), [true, true]);
});
