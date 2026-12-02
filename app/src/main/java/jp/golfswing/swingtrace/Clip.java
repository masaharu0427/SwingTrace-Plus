package jp.golfswing.swingtrace;

import android.content.Context;
import android.graphics.Bitmap;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMetadataRetriever;
import android.net.Uri;


final class Clip {
    final Context context;
    final Uri uri;
    final int width;
    final int height;
    final int originalWidth;
    final int originalHeight;
    final int rotation;
    final double fps;
    final long durationMs;
    final long sourceDurationMs, startMs;
    final int frameCount;
    final long sourceFrameCount;

    Clip(Context context, Uri uri) throws Exception {
        this(context, uri, 0, -1);
    }

    Clip(Context context, Uri uri, long requestedStart, long requestedEnd) throws Exception {
        this.context = context.getApplicationContext();
        this.uri = uri;
        long count;
        try (MediaMetadataRetriever reader = open()) {
            sourceDurationMs = Long.parseLong(reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION));
            int sourceWidth = Integer.parseInt(reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH));
            int sourceHeight = Integer.parseInt(reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT));
            String rotationValue = reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION);
            rotation = rotationValue == null ? 0 : Math.floorMod(Integer.parseInt(rotationValue), 360);
            boolean portraitRotation = rotation == 90 || rotation == 270;
            originalWidth = portraitRotation ? sourceHeight : sourceWidth;
            originalHeight = portraitRotation ? sourceWidth : sourceHeight;
            double scale = Math.min(1.0, 1280.0 / Math.max(sourceWidth, sourceHeight));
            width = Math.max(2, ((int) (originalWidth * scale)) & ~1);
            height = Math.max(2, ((int) (originalHeight * scale)) & ~1);
            String frameCount = reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT);
            count = frameCount == null ? 0 : Long.parseLong(frameCount);
        }
        if (sourceDurationMs > 60_050) throw new IllegalArgumentException("60秒以内のスイング動画を選んでください。");
        if (sourceDurationMs <= 0) throw new IllegalArgumentException("動画の長さを読み取れませんでした。");
        startMs = Math.max(0, Math.min(requestedStart, sourceDurationMs - 1));
        long endMs = requestedEnd < 0 ? sourceDurationMs : Math.min(sourceDurationMs, requestedEnd);
        if (endMs <= startMs) throw new IllegalArgumentException("解析範囲が無効です。");
        durationMs = endMs - startMs;
        sourceFrameCount = count;
        double frameRate = count * 1000.0 / sourceDurationMs;
        if (!Double.isFinite(frameRate) || frameRate < 1) frameRate = readFrameRate();
        fps = Math.min(60, frameRate);
        frameCount = Math.max(1, Math.min(3600, (int) Math.round(durationMs * fps / 1000)));
    }

    private double readFrameRate() {
        MediaExtractor extractor = new MediaExtractor();
        try {
            extractor.setDataSource(context, uri, null);
            for (int i = 0; i < extractor.getTrackCount(); i++) {
                MediaFormat format = extractor.getTrackFormat(i);
                String mime = format.getString(MediaFormat.KEY_MIME);
                if (mime != null && mime.startsWith("video/") && format.containsKey(MediaFormat.KEY_FRAME_RATE)) {
                    return Math.max(1, format.getInteger(MediaFormat.KEY_FRAME_RATE));
                }
            }
        } catch (Exception ignored) {
            // A 30 fps time grid also supports containers without nominal frame rate metadata.
        } finally {
            extractor.release();
        }
        return 30;
    }

    MediaMetadataRetriever open() {
        MediaMetadataRetriever reader = new MediaMetadataRetriever();
        try {
            reader.setDataSource(context, uri);
            return reader;
        } catch (RuntimeException error) {
            try { reader.close(); } catch (Exception ignored) {}
            throw error;
        }
    }

    Bitmap frame(MediaMetadataRetriever reader, long timeUs) {
        return frame(reader, timeUs, false);
    }

    private Bitmap frame(MediaMetadataRetriever reader, long timeUs, boolean original) {
        long sampleUs = sourceTime(timeUs);
        Bitmap bitmap = original
                ? reader.getFrameAtTime(sampleUs, MediaMetadataRetriever.OPTION_CLOSEST)
                : reader.getScaledFrameAtTime(sampleUs, MediaMetadataRetriever.OPTION_CLOSEST, width, height);
        if (bitmap == null) throw new IllegalStateException("映像のコマを取得できませんでした。端末に保存したMP4でお試しください。");
        if (original) {
            if (bitmap.getWidth() == originalWidth && bitmap.getHeight() == originalHeight) return bitmap;
            bitmap.recycle();
            throw new IllegalStateException("元の解像度で映像を読み出せませんでした。「縮小」で保存できます。");
        }
        if (bitmap.getWidth() == width && bitmap.getHeight() == height) return bitmap;
        Bitmap resized = Bitmap.createScaledBitmap(bitmap, width, height, true);
        if (resized != bitmap) bitmap.recycle();
        return resized;
    }

    long sourceTime(long relativeUs) { return startMs * 1000 + Math.min(relativeUs, durationMs * 1000 - 1); }

    long time(int frame) { return Math.round(frame * 1_000_000 / fps); }

    FrameReader openFrames(long startUs, boolean sequential, boolean original) throws SequentialReadFailure {
        return sequential ? openSequential(startUs, original) : openCompatible(original);
    }

    private FrameReader openSequential(long startUs, boolean original) throws SequentialReadFailure {
        try {
            return new SequentialFrames(this, sourceTime(startUs), original ? originalWidth : width,
                    original ? originalHeight : height);
        } catch (Exception failure) {
            throw new SequentialReadFailure(failure);
        }
    }

    private FrameReader openCompatible(boolean original) {
        MediaMetadataRetriever reader = open();
        return new FrameReader() {
            @Override public Sample frame(long timeUs) {
                return new Sample(Clip.this.frame(reader, timeUs, original), timeUs);
            }

            @Override public void close() throws Exception {
                reader.close();
            }
        };
    }

    Sample readSample(FrameReader reader, long timeUs, boolean sequential) throws Exception {
        try {
            return reader.frame(sequential ? sourceTime(timeUs) : Math.min(timeUs, durationMs * 1000 - 1));
        } catch (InterruptedException cancelled) {
            throw cancelled;
        } catch (Exception failure) {
            if (sequential) throw new SequentialReadFailure(failure);
            throw failure;
        }
    }

    interface FrameReader extends AutoCloseable {
        Sample frame(long timeUs) throws Exception;
    }

    record Sample(Bitmap bitmap, long timeUs) {}

    static final class SequentialReadFailure extends Exception {
        SequentialReadFailure(Exception failure) { super(failure); }
    }

}
