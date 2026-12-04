package ru.recoin.common.recording;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

final class MjpegVideo implements AutoCloseable {
    private static final long PART_LIMIT = 1_800_000_000L;
    private final Path path;
    private final Path partial;
    private final RandomAccessFile file;
    private final List<IndexEntry> index = new ArrayList<>();
    private final long totalFrames;
    private final long streamFrames;
    private final long movie;

    MjpegVideo(Path path, int width, int height, int fps) throws IOException {
        this.path = path;
        partial = Files.createTempFile(path.getParent(), "recording-", ".part");
        try {
            file = new RandomAccessFile(partial.toFile(), "rw");
        } catch (IOException failure) {
            Files.deleteIfExists(partial);
            throw failure;
        }
        try {
            tag("RIFF");
            number(0);
            tag("AVI ");
            long header = startList("hdrl");
            tag("avih");
            number(56);
            number(1_000_000 / fps);
            number(0);
            number(0);
            number(0x10);
            totalFrames = file.getFilePointer();
            number(0);
            number(0);
            number(1);
            number(0);
            number(width);
            number(height);
            zeroes(16);

            long stream = startList("strl");
            tag("strh");
            number(56);
            tag("vids");
            tag("MJPG");
            zeroes(12);
            number(1);
            number(fps);
            number(0);
            streamFrames = file.getFilePointer();
            number(0);
            number(0);
            number(-1);
            number(0);
            number(0);
            file.writeShort(Short.reverseBytes((short) width));
            file.writeShort(Short.reverseBytes((short) height));

            tag("strf");
            number(40);
            number(40);
            number(width);
            number(height);
            file.writeShort(Short.reverseBytes((short) 1));
            file.writeShort(Short.reverseBytes((short) 24));
            tag("MJPG");
            number(width * height * 3);
            zeroes(16);
            finishList(stream);
            finishList(header);
            movie = startList("movi");
        } catch (IOException failure) {
            abort();
            throw failure;
        }
    }

    boolean canAppend(int frameBytes) throws IOException {
        return file.getFilePointer() + frameBytes + 16L * (index.size() + 1) + 24L < PART_LIMIT;
    }

    void frame(byte[] jpeg) throws IOException {
        index.add(new IndexEntry((int) (file.getFilePointer() - movie - 4), jpeg.length));
        tag("00dc");
        number(jpeg.length);
        file.write(jpeg);
        if ((jpeg.length & 1) != 0) file.write(0);
    }

    @Override
    public void close() throws IOException {
        try (file) {
            finishList(movie);
            tag("idx1");
            number(index.size() * 16);
            for (IndexEntry entry : index) {
                tag("00dc");
                number(0x10);
                number(entry.offset());
                number(entry.size());
            }
            patch(4, (int) (file.getFilePointer() - 8));
            patch(totalFrames, index.size());
            patch(streamFrames, index.size());
        } catch (IOException failure) {
            Files.deleteIfExists(partial);
            throw failure;
        }
        if (index.isEmpty()) Files.deleteIfExists(partial);
        else Files.move(partial, path);
    }

    void abort() throws IOException {
        try {
            file.close();
        } finally {
            Files.deleteIfExists(partial);
        }
    }

    private long startList(String type) throws IOException {
        tag("LIST");
        long sizeAt = file.getFilePointer();
        number(0);
        tag(type);
        return sizeAt;
    }

    private void finishList(long sizeAt) throws IOException {
        patch(sizeAt, (int) (file.getFilePointer() - sizeAt - 4));
    }

    private void patch(long offset, int value) throws IOException {
        long end = file.getFilePointer();
        file.seek(offset);
        number(value);
        file.seek(end);
    }

    private void tag(String tag) throws IOException {
        file.writeBytes(tag);
    }

    private void number(int value) throws IOException {
        file.writeInt(Integer.reverseBytes(value));
    }

    private void zeroes(int count) throws IOException {
        file.write(new byte[count]);
    }

    private record IndexEntry(int offset, int size) {}
}
