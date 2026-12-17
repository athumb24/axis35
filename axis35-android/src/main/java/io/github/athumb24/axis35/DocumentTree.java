package io.github.athumb24.axis35;

import android.content.ContentResolver;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.provider.DocumentsContract.Document;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Enumerates a user-selected Storage Access Framework document tree. */
final class DocumentTree {
    private static final String[] CHILD_COLUMNS = {
        Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE
    };

    private DocumentTree() {}

    static List<FileEntry> read(ContentResolver resolver, Uri tree) throws IOException {
        if (!DocumentsContract.isTreeUri(tree)) {
            throw new IOException("Expected a document tree");
        }
        ArrayDeque<Directory> directories = new ArrayDeque<>();
        Set<String> visited = new HashSet<>();
        List<FileEntry> files = new ArrayList<>();
        directories.add(new Directory(DocumentsContract.getTreeDocumentId(tree), ""));
        while (!directories.isEmpty()) {
            if (Thread.currentThread().isInterrupted()) {
                throw new IOException("Document scan interrupted");
            }
            Directory directory = directories.removeFirst();
            if (!visited.add(directory.id)) {
                continue;
            }
            Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, directory.id);
            try (Cursor cursor = resolver.query(children, CHILD_COLUMNS, null, null, null)) {
                if (cursor == null) {
                    throw new IOException("Unable to read the selected document tree");
                }
                while (cursor.moveToNext()) {
                    String id = cursor.getString(0);
                    String name = cursor.getString(1);
                    if (id == null || name == null || name.isEmpty()) {
                        continue;
                    }
                    if (Document.MIME_TYPE_DIR.equals(cursor.getString(2))) {
                        directories.add(new Directory(id, directory.path + name + "/"));
                    } else {
                        Uri uri = DocumentsContract.buildDocumentUriUsingTree(tree, id);
                        files.add(new FileEntry(uri, name, directory.path));
                    }
                }
            }
        }
        return files;
    }

    private static final class Directory {
        final String id;
        final String path;

        Directory(String id, String path) {
            this.id = id;
            this.path = path;
        }
    }

    static final class FileEntry {
        final Uri uri;
        final String name;
        final String directory;

        FileEntry(Uri uri, String name, String directory) {
            this.uri = uri;
            this.name = name;
            this.directory = directory;
        }
    }
}
