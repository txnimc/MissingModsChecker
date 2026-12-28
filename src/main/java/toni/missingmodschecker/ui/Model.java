package toni.missingmodschecker.ui;

import toni.missingmodschecker.ui.Entry.State;

import java.util.ArrayList;
import java.util.List;

/** The files and their states. Event thread only. */
final class Model {
    interface Listener {
        /** With stateChanged false, only the download progress moved. */
        void changed(Entry entry, boolean stateChanged);
    }

    final List<Entry> entries;
    private final List<Listener> listeners = new ArrayList<>();

    Model(List<Entry> entries) {
        this.entries = List.copyOf(entries);
    }

    void listen(Listener listener) {
        listeners.add(listener);
    }

    void set(Entry entry, State state) {
        if (entry.state == state || entry.state == State.INSTALLED) return;
        entry.state = state;
        entry.progress = state == State.DOWNLOADING ? -1 : 0;
        entry.shown = 0;
        listeners.forEach(l -> l.changed(entry, true));
    }

    void progress(Entry entry, double progress) {
        if (entry.state != State.DOWNLOADING || entry.progress == progress) return;
        entry.progress = progress;
        listeners.forEach(l -> l.changed(entry, false));
    }

    int count(State state) {
        return (int) entries.stream().filter(e -> e.state == state).count();
    }

    int installed() {
        return count(State.INSTALLED);
    }

    /** Files that nobody has started yet, or that need another try. */
    int idle() {
        return count(State.WAITING) + count(State.FAILED);
    }

    /** Whether everything the main button would start has failed before. */
    boolean onlyRetries() {
        return idle() > 0 && idle() == count(State.FAILED);
    }

    boolean untouched() {
        return count(State.WAITING) == entries.size();
    }

    boolean finished() {
        return installed() == entries.size();
    }
}
