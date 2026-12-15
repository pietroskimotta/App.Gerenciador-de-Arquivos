package br.com.pasta.arquivos;

import android.content.ContentResolver;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.provider.DocumentsContract.Document;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

final class Documents {
    private static final String[] COLUMNS = {
        Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE,
        Document.COLUMN_SIZE, Document.COLUMN_LAST_MODIFIED, Document.COLUMN_FLAGS
    };

    static final class Entry {
        final Uri uri;
        final String name;
        final String mime;
        final long size;
        final long modified;
        final int flags;

        Entry(Uri uri, String name, String mime, long size, long modified, int flags) {
            this.uri = uri;
            this.name = name == null || name.isEmpty() ? "Sem nome" : name;
            this.mime = mime == null ? "application/octet-stream" : mime;
            this.size = size;
            this.modified = modified;
            this.flags = flags;
        }

        boolean folder() {
            return Document.MIME_TYPE_DIR.equals(mime);
        }

        boolean supports(int flag) {
            return (flags & flag) != 0;
        }
    }

    static final class IncompleteCopyException extends IOException {
        private static final long serialVersionUID = 1L;

        IncompleteCopyException(Throwable failure, Throwable cleanupFailure) {
            super("A cópia falhou e um arquivo incompleto pode ter ficado no destino.", failure);
            addSuppressed(cleanupFailure);
        }
    }

    private final ContentResolver resolver;

    Documents(ContentResolver resolver) {
        this.resolver = resolver;
    }

    Entry read(Uri uri) throws IOException {
        try (Cursor cursor = resolver.query(uri, COLUMNS, null, null, null)) {
            if (cursor == null || !cursor.moveToFirst()) {
                throw new IOException("Pasta indisponível");
            }
            return entry(cursor, uri);
        }
    }

    List<Entry> children(Uri parent) throws IOException {
        Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(
            parent, DocumentsContract.getDocumentId(parent));
        List<Entry> entries = new ArrayList<>();
        try (Cursor cursor = resolver.query(children, COLUMNS, null, null, null)) {
            if (cursor == null || cursor.getExtras().getString(DocumentsContract.EXTRA_ERROR) != null) {
                throw new IOException("Falha ao listar pasta");
            }
            while (cursor.moveToNext()) {
                Uri uri = DocumentsContract.buildDocumentUriUsingTree(parent, cursor.getString(0));
                entries.add(entry(cursor, uri));
            }
        }
        return entries;
    }

    private Entry entry(Cursor cursor, Uri uri) {
        return new Entry(uri, cursor.getString(1), cursor.getString(2),
            cursor.isNull(3) ? -1 : cursor.getLong(3),
            cursor.isNull(4) ? 0 : cursor.getLong(4), cursor.getInt(5));
    }

    void createFolder(Uri parent, String name) throws IOException {
        create(parent, Document.MIME_TYPE_DIR, name);
    }

    void rename(Uri uri, String name) throws IOException {
        if (DocumentsContract.renameDocument(resolver, uri, name) == null) {
            throw new IOException("Falha ao renomear");
        }
    }

    void delete(Uri uri) throws IOException {
        if (!DocumentsContract.deleteDocument(resolver, uri)) {
            throw new IOException("Falha ao excluir");
        }
    }

    void copy(Entry source, Uri parent) throws IOException {
        Uri destination = null;
        try (InputStream input = resolver.openInputStream(source.uri)) {
            if (input == null) {
                throw new IOException("Origem indisponível");
            }
            destination = create(parent, source.mime, source.name);
            try (OutputStream output = resolver.openOutputStream(destination, "w")) {
                if (output == null) {
                    throw new IOException("Destino indisponível");
                }
                byte[] buffer = new byte[64 * 1024];
                int count;
                while ((count = input.read(buffer)) != -1) {
                    output.write(buffer, 0, count);
                }
            }
        } catch (IOException | RuntimeException failure) {
            if (destination != null) {
                try {
                    delete(destination);
                } catch (IOException | RuntimeException cleanupFailure) {
                    throw new IncompleteCopyException(failure, cleanupFailure);
                }
            }
            throw failure;
        }
    }

    private Uri create(Uri parent, String mime, String name) throws IOException {
        Uri created = DocumentsContract.createDocument(resolver, parent, mime, name);
        if (created == null) {
            throw new IOException("Falha ao criar item");
        }
        return created;
    }
}
