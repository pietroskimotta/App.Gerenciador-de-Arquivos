package br.com.pasta.arquivos;

import android.content.ContentResolver;
import android.database.Cursor;
import android.net.Uri;
import android.os.CancellationSignal;
import android.provider.DocumentsContract;
import android.provider.DocumentsContract.Document;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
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

    static final class MoveException extends IOException {
        private static final long serialVersionUID = 1L;
        final boolean destinationWritten;

        MoveException(String message) {
            super(message);
            destinationWritten = false;
        }

        MoveException(Throwable cause) {
            super("O arquivo foi copiado, mas não foi possível confirmar a remoção da origem.", cause);
            destinationWritten = true;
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

    static boolean canMove(Entry entry) {
        return !entry.folder() && (entry.supports(Document.FLAG_SUPPORTS_MOVE)
            || (!entry.supports(Document.FLAG_VIRTUAL_DOCUMENT)
                && entry.supports(Document.FLAG_SUPPORTS_DELETE)));
    }

    Entry read(Uri uri) throws IOException {
        return read(uri, null);
    }

    private Entry read(Uri uri, CancellationSignal signal) throws IOException {
        try (Cursor cursor = resolver.query(uri, COLUMNS, null, null, null, signal)) {
            if (cursor == null || !cursor.moveToFirst()) {
                throw new IOException("Pasta indisponível");
            }
            return entry(cursor, uri);
        }
    }

    List<Entry> children(Uri parent) throws IOException {
        return children(parent, null, false);
    }

    private List<Entry> children(Uri parent, CancellationSignal signal, boolean requireComplete) throws IOException {
        Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(
            parent, DocumentsContract.getDocumentId(parent));
        List<Entry> entries = new ArrayList<>();
        try (Cursor cursor = resolver.query(children, COLUMNS, null, null, null, signal)) {
            if (cursor == null || cursor.getExtras().getString(DocumentsContract.EXTRA_ERROR) != null
                    || (requireComplete && cursor.getExtras().getBoolean(DocumentsContract.EXTRA_LOADING))) {
                throw new IOException("Falha ao listar pasta");
            }
            while (cursor.moveToNext()) {
                Uri uri = DocumentsContract.buildDocumentUriUsingTree(parent, cursor.getString(0));
                entries.add(entry(cursor, uri));
            }
        }
        return entries;
    }

    enum FolderMeasure {
        SIZE, FILE_COUNT, SUBFOLDER_COUNT, LAST_MODIFIED
    }

    static final class FolderContents {
        final long bytes;
        final long files;
        final long subfolders;

        FolderContents(long bytes, long files, long subfolders) {
            this.bytes = bytes;
            this.files = files;
            this.subfolders = subfolders;
        }

        static long sumSizes(long first, long second) {
            return first < 0 || second < 0 || first > Long.MAX_VALUE - second ? -1 : first + second;
        }
    }

    long measureFolder(Uri root, CancellationSignal signal, FolderMeasure measure) throws IOException {
        if (measure == FolderMeasure.LAST_MODIFIED) {
            return readFolder(root, signal).modified;
        }
        FolderContents contents = folderContents(root, signal);
        switch (measure) {
            case FILE_COUNT:
                return contents.files;
            case SUBFOLDER_COUNT:
                return contents.subfolders;
            case SIZE:
                if (contents.bytes < 0L) {
                    throw new IOException("Tamanho indisponível");
                }
                return contents.bytes;
            default:
                throw new IllegalArgumentException("Unsupported folder measure: " + measure);
        }
    }

    Entry readFolder(Uri root, CancellationSignal signal) throws IOException {
        signal.throwIfCanceled();
        Entry folder = read(root, signal);
        if (!folder.folder()) {
            throw new IOException("Pasta indisponível");
        }
        return folder;
    }

    FolderContents folderContents(Uri root, CancellationSignal signal) throws IOException {
        return folderContents(readFolder(root, signal), signal);
    }

    FolderContents folderContents(Entry folder, CancellationSignal signal) throws IOException {
        Uri root = folder.uri;
        long bytes = 0L;
        long files = 0L;
        long subfolders = 0L;
        ArrayDeque<Uri> pending = new ArrayDeque<>();
        HashSet<Uri> seen = new HashSet<>();
        pending.push(root);
        seen.add(root);
        while (!pending.isEmpty()) {
            signal.throwIfCanceled();
            for (Entry child : children(pending.pop(), signal, true)) {
                if (!seen.add(child.uri)) {
                    continue;
                }
                if (child.folder()) {
                    pending.push(child.uri);
                    subfolders++;
                } else {
                    files++;
                    bytes = FolderContents.sumSizes(bytes, child.size);
                }
            }
        }
        return new FolderContents(bytes, files, subfolders);
    }

    private Entry entry(Cursor cursor, Uri uri) {
        return new Entry(uri, cursor.getString(1), cursor.getString(2),
            cursor.isNull(3) ? -1 : cursor.getLong(3),
            cursor.isNull(4) ? 0 : cursor.getLong(4), cursor.getInt(5));
    }

    Uri createFolder(Uri parent, String name) throws IOException {
        return create(parent, Document.MIME_TYPE_DIR, name);
    }

    Uri rename(Uri uri, String name) throws IOException {
        Uri renamed = DocumentsContract.renameDocument(resolver, uri, name);
        if (renamed == null) {
            throw new IOException("Falha ao renomear");
        }
        return renamed;
    }

    void delete(Uri uri) throws IOException {
        if (!DocumentsContract.deleteDocument(resolver, uri)) {
            throw new IOException("Falha ao excluir");
        }
    }

    Uri copy(Entry source, Uri parent) throws IOException {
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
        return destination;
    }

    void move(Uri sourceUri, Uri sourceParent, Uri destinationParent) throws IOException {
        if (sourceParent.equals(destinationParent)) {
            throw new MoveException("Escolha uma pasta diferente da origem.");
        }
        Entry source = read(sourceUri);
        if (!canMove(source)) {
            throw new MoveException("O provedor não permite mover este arquivo.");
        }
        for (Entry sibling : children(destinationParent)) {
            if (source.name.equals(sibling.name)) {
                throw new MoveException("Já existe um item com esse nome na pasta de destino.");
            }
        }

        if (source.supports(Document.FLAG_SUPPORTS_MOVE)) {
            if (DocumentsContract.moveDocument(resolver, source.uri, sourceParent, destinationParent) == null) {
                throw new IOException("Falha ao mover arquivo");
            }
            return;
        }

        Uri destination = copy(source, destinationParent);
        try {
            Entry copied = read(destination);
            if (!source.name.equals(copied.name)
                    || (source.size >= 0 && copied.size >= 0 && source.size != copied.size)) {
                throw new IOException("A cópia no destino tem nome ou tamanho diferente do original");
            }
            Entry currentSource = read(source.uri);
            if (source.size != currentSource.size || source.modified != currentSource.modified) {
                throw new IOException("O arquivo de origem foi alterado durante a cópia");
            }
            delete(source.uri);
        } catch (IOException | RuntimeException failure) {
            // Keep the completed destination when removing the source is uncertain.
            throw new MoveException(failure);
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
