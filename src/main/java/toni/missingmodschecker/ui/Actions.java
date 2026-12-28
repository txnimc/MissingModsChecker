package toni.missingmodschecker.ui;

/** What the buttons do. */
interface Actions {
    void download(Entry entry);

    void downloadAll();

    void openModsFolder();

    void close();
}
