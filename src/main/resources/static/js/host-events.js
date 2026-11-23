// Opens the host's live update stream once per page, however many fragments include this script,
// and passes every state on as a 'hoststate' event on the document
if (!window.hostEventsStarted) {
    window.hostEventsStarted = true;
    const events = new EventSource('/host/events');
    events.addEventListener('state', e => document.dispatchEvent(new CustomEvent('hoststate', { detail: JSON.parse(e.data) })));
    events.addEventListener('ended', () => location.href = '/');
}
