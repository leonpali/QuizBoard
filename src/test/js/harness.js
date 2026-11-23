const { JSDOM, VirtualConsole } = require('jsdom');
const fs = require('node:fs');
const path = require('node:path');

const resources = path.join(__dirname, '../../main/resources');

function parse(template) {
    return new JSDOM(fs.readFileSync(path.join(resources, 'templates', template), 'utf8')).window.document;
}

// Thymeleaf doesn't run here, so th:src scripts are inlined from static/ and th:attr values are set by the test
function inlineScripts(root) {
    root.querySelectorAll('script[th\\:src]').forEach(script => {
        const file = script.getAttribute('th:src').replace(/^@\{\/?/, '').replace(/}$/, '');
        script.removeAttribute('th:src');
        script.textContent = fs.readFileSync(path.join(resources, 'static', file), 'utf8');
    });
}

function fragment(template, attributes = {}) {
    const root = parse(template).querySelector('[th\\:fragment]');
    inlineScripts(root);
    Object.entries(attributes).forEach(([name, value]) => root.setAttribute(name, value));
    return root.outerHTML;
}

function playPage(inputs) {
    const doc = parse('play.html');
    const template = doc.querySelector('section[data-input], section[th\\:each]');
    inputs.forEach(key => {
        const section = template.cloneNode(false);
        section.setAttribute('data-input', key);
        section.innerHTML = fragment(`inputs/${key}.html`);
        template.before(section);
    });
    template.remove();
    return doc.documentElement.outerHTML;
}

function hostPage(content) {
    return `<html><body>${content}${fragment('fragments/submissions.html')}</body></html>`;
}

class FakeEventSource {
    static CLOSED = 2;

    constructor(url, opened) {
        this.url = url;
        this.listeners = {};
        this.readyState = 1;
        opened.push(this);
    }

    addEventListener(name, listener) {
        this.listeners[name] = listener;
    }

    close() {
        this.readyState = FakeEventSource.CLOSED;
    }

    emit(name, data = '') {
        this.listeners[name]({ data: typeof data === 'string' ? data : JSON.stringify(data) });
    }
}

// respond(request) returns the JSON the server would answer with, or null for a failed request
function open(html, { url = 'http://localhost/', respond = () => ({}) } = {}) {
    const streams = [];
    const requests = [];
    const navigations = [];
    const virtualConsole = new VirtualConsole();
    virtualConsole.on('jsdomError', error => {
        if (error.message.startsWith('Not implemented: navigation')) navigations.push(error.message);
        else throw error;
    });

    const dom = new JSDOM(html, {
        url,
        runScripts: 'dangerously',
        virtualConsole,
        beforeParse(window) {
            window.EventSource = class extends FakeEventSource {
                constructor(streamUrl) {
                    super(streamUrl, streams);
                }
            };
            window.fetch = async (requestUrl, options = {}) => {
                const request = { url: requestUrl, method: options.method, body: options.body ? options.body.toString() : null };
                requests.push(request);
                const answer = respond(request);
                return { ok: answer !== null, json: async () => answer };
            };
        },
    });
    const document = dom.window.document;

    return {
        window: dom.window,
        document,
        streams,
        requests,
        navigations,
        stream: () => streams[0],
        settle: () => new Promise(resolve => setTimeout(resolve, 0)),
        text: selector => document.querySelector(selector).textContent,
        visible: selector => [...document.querySelectorAll(selector)].filter(element => !element.closest('[hidden]')),
    };
}

module.exports = { fragment, playPage, hostPage, open };
