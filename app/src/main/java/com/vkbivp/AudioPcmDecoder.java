package com.vkbivp;

import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.channels.FileChannel;

/**
 * 把 mp3/m4a/flac/wav 等系统支持的音频解码成 16bit 小端 PCM。
 *
 * <p>MDX-Net 需要 44.1kHz 双声道浮点采样。这里先落盘成 PCM，避免整首歌
 * 的 float 数组同时驻留 Java 堆；后续分离按 20~30 秒分块从文件读取。</p>
 */
public final class AudioPcmDecoder {

    public static final class PcmInfo {
        public final File file;
        public final int sampleRate;
        public final int channels;
        public final long frames;

        PcmInfo(File file, int sampleRate, int channels, long frames) {
            this.file = file;
            this.sampleRate = sampleRate;
            this.channels = channels;
            this.frames = frames;
        }
    }

    private AudioPcmDecoder() {}

    private static void writeFully(FileChannel channel, ByteBuffer buffer) throws IOException {
        while (buffer.hasRemaining()) channel.write(buffer);
    }

    /**
     * @param source 任意 MediaExtractor 能识别的音频文件
     * @param target 输出裸 PCM（PCM16LE，交织）
     */
    public static PcmInfo decode(File source, File target) throws IOException {
        if (source == null || !source.isFile() || source.length() <= 0) {
            throw new IOException("音频文件不存在");
        }
        if (target.exists() && !target.delete()) {
            throw new IOException("无法清理旧 PCM 缓存");
        }

        MediaExtractor extractor = new MediaExtractor();
        MediaCodec codec = null;
        FileOutputStream fos = null;
        try {
            extractor.setDataSource(source.getAbsolutePath());
            int track = -1;
            MediaFormat inputFormat = null;
            for (int i = 0; i < extractor.getTrackCount(); i++) {
                MediaFormat f = extractor.getTrackFormat(i);
                String mime = f.getString(MediaFormat.KEY_MIME);
                if (mime != null && mime.startsWith("audio/")) {
                    track = i;
                    inputFormat = f;
                    break;
                }
            }
            if (track < 0 || inputFormat == null) throw new IOException("没有可解码的音轨");
            extractor.selectTrack(track);

            int sampleRate = inputFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)
                    ? inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE) : 44100;
            int channels = inputFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)
                    ? inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT) : 2;
            if (channels <= 0) channels = 2;

            String mime = inputFormat.getString(MediaFormat.KEY_MIME);
            codec = MediaCodec.createDecoderByType(mime);
            codec.configure(inputFormat, null, null, 0);
            codec.start();

            fos = new FileOutputStream(target);
            FileChannel outChannel = fos.getChannel();
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            boolean inputDone = false;
            boolean outputDone = false;
            byte[] pcm16 = new byte[8192];

            while (!outputDone) {
                if (!inputDone) {
                    int inIndex = codec.dequeueInputBuffer(10000);
                    if (inIndex >= 0) {
                        ByteBuffer input = codec.getInputBuffer(inIndex);
                        if (input == null) throw new IOException("解码器输入缓冲为空");
                        input.clear();
                        int size = extractor.readSampleData(input, 0);
                        if (size < 0) {
                            codec.queueInputBuffer(inIndex, 0, 0, 0,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                            inputDone = true;
                        } else {
                            codec.queueInputBuffer(inIndex, 0, size,
                                    extractor.getSampleTime(), 0);
                            extractor.advance();
                        }
                    }
                }

                int outIndex = codec.dequeueOutputBuffer(info, 10000);
                if (outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    MediaFormat outFormat = codec.getOutputFormat();
                    if (outFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                        sampleRate = outFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE);
                    }
                    if (outFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                        int c = outFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                        if (c > 0 && c != channels) throw new IOException("解码声道数在播放中发生变化");
                    }
                    continue;
                }
                if (outIndex == MediaCodec.INFO_TRY_AGAIN_LATER) continue;
                if (outIndex < 0) continue;

                ByteBuffer output = codec.getOutputBuffer(outIndex);
                if (output != null && info.size > 0) {
                    output.position(info.offset);
                    output.limit(info.offset + info.size);
                    int pcmEncoding = 2; // AudioFormat.ENCODING_PCM_16BIT
                    try {
                        MediaFormat outFormat = codec.getOutputFormat();
                        if (outFormat.containsKey("pcm-encoding")) {
                            pcmEncoding = outFormat.getInteger("pcm-encoding");
                        }
                    } catch (Exception ignored) {}

                    if (pcmEncoding == 4) { // AudioFormat.ENCODING_PCM_FLOAT
                        FloatBuffer fb = output.order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer();
                        int floats = fb.remaining();
                        if (pcm16.length < floats * 2) pcm16 = new byte[floats * 2];
                        for (int i = 0; i < floats; i++) {
                            float v = fb.get();
                            if (v > 1f) v = 1f;
                            if (v < -1f) v = -1f;
                            short s = (short) (v * 32767f);
                            pcm16[i * 2] = (byte) (s & 0xff);
                            pcm16[i * 2 + 1] = (byte) ((s >> 8) & 0xff);
                        }
                        writeFully(outChannel, ByteBuffer.wrap(pcm16, 0, floats * 2));
                    } else {
                        ByteBuffer slice = output.slice();
                        int remaining = slice.remaining();
                        if (pcm16.length < remaining) pcm16 = new byte[remaining];
                        slice.get(pcm16, 0, remaining);
                        writeFully(outChannel, ByteBuffer.wrap(pcm16, 0, remaining));
                    }
                }
                codec.releaseOutputBuffer(outIndex, false);
                if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outputDone = true;
            }

            long frames = target.length() / (2L * channels);
            return new PcmInfo(target, sampleRate, channels, frames);
        } catch (Exception e) {
            if (target.exists()) target.delete();
            if (e instanceof IOException) throw (IOException) e;
            throw new IOException("音频解码失败：" + e.getMessage(), e);
        } finally {
            try { if (fos != null) fos.close(); } catch (Exception ignored) {}
            try { if (codec != null) { codec.stop(); codec.release(); } } catch (Exception ignored) {}
            try { extractor.release(); } catch (Exception ignored) {}
        }
    }
}
