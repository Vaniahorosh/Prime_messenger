package com.messenger.prime

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ColorMatrix
import android.graphics.Matrix
import android.graphics.RectF
import android.graphics.SurfaceTexture
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.GLUtils
import android.util.Log
import android.view.Surface
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Hardware-accelerated video editor exporter supporting:
 * - Fast lossless trim / mute remux when no visual or speed edits are applied
 * - OpenGL ES 2.0 + MediaCodec transcoding for ColorMatrix filters, crop, rotation,
 *   flip, skew, playback speed (with synced AAC audio), and DrawingView bitmap overlay.
 */
object VideoEditorExporter {

    private const val TAG = "VideoEditorExporter"
    private const val TIMEOUT_US = 10_000L

    data class ExportRequest(
        val sourceUri: Uri,
        val outputFile: File,
        val trimStartMs: Long,
        val trimEndMs: Long,
        val totalDurationMs: Long,
        val speed: Float = 1.0f,
        val isMuted: Boolean = false,
        val isHdQuality: Boolean = true,
        val colorMatrix: ColorMatrix = ColorMatrix(),
        val hasColorChanges: Boolean = false,
        val hasGeometryChange: Boolean = false,
        val displayMatrix: Matrix = Matrix(),
        val sourceDisplayWidth: Int = 0,
        val sourceDisplayHeight: Int = 0,
        val viewWidth: Int = 0,
        val viewHeight: Int = 0,
        val outputRegionInView: RectF? = null,
        val drawingBitmap: Bitmap? = null,
        val cancelFlag: AtomicBoolean = AtomicBoolean(false),
        val onProgress: (percent: Int, statusText: String) -> Unit = { _, _ -> }
    )

    fun export(context: Context, req: ExportRequest): Boolean {
        val tempSource = ensureSeekableLocalFile(context, req.sourceUri) ?: return false
        val shouldDeleteTemp = tempSource.isTempCopy
        val inputFile = tempSource.file

        try {
            if (req.cancelFlag.get()) return false

            val canFastRemux = !req.hasColorChanges &&
                !req.hasGeometryChange &&
                req.drawingBitmap == null &&
                abs(req.speed - 1.0f) < 0.01f &&
                req.isHdQuality

            if (canFastRemux) {
                req.onProgress(20, "Быстрое сохранение видео…")
                val isFullDuration = req.trimStartMs <= 60L &&
                    (req.totalDurationMs <= 0L || req.trimEndMs >= req.totalDurationMs - 60L)
                if (isFullDuration && !req.isMuted) {
                    inputFile.copyTo(req.outputFile, overwrite = true)
                    req.onProgress(100, "Готово")
                    return !req.cancelFlag.get() && req.outputFile.exists() && req.outputFile.length() > 0L
                }
                val ok = remuxTrimAndOptionalMute(
                    inputFile = inputFile,
                    outputFile = req.outputFile,
                    startMs = req.trimStartMs,
                    endMs = req.trimEndMs,
                    muteAudio = req.isMuted,
                    cancelFlag = req.cancelFlag
                )
                if (ok) {
                    req.onProgress(100, "Готово")
                    return true
                }
                if (req.cancelFlag.get()) return false
            }

            return transcodeWithGl(inputFile, req)
        } catch (t: Throwable) {
            Log.e(TAG, "Video export failed", t)
            return false
        } finally {
            if (shouldDeleteTemp) {
                try { inputFile.delete() } catch (_: Throwable) {}
            }
        }
    }

    private data class LocalSource(val file: File, val isTempCopy: Boolean)

    private fun ensureSeekableLocalFile(context: Context, uri: Uri): LocalSource? {
        if ("file".equals(uri.scheme, ignoreCase = true)) {
            val p = uri.path
            if (p != null) {
                val f = File(p)
                if (f.exists() && f.length() > 0L) return LocalSource(f, false)
            }
        }
        return try {
            val tmp = File(context.cacheDir, "ved_src_${System.currentTimeMillis()}.mp4")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tmp).use { out ->
                    input.copyTo(out)
                    out.flush()
                }
            }
            if (tmp.exists() && tmp.length() > 0L) LocalSource(tmp, true) else null
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to copy source URI to cache", t)
            null
        }
    }

    private fun getVideoMetadata(file: File): Triple<Int, Int, Int> {
        var retriever: MediaMetadataRetriever? = null
        return try {
            retriever = MediaMetadataRetriever()
            retriever.setDataSource(file.absolutePath)
            val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 1280
            val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 720
            val rot = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            if (rot % 180 != 0) Triple(h, w, rot) else Triple(w, h, rot)
        } catch (_: Throwable) {
            Triple(1280, 720, 0)
        } finally {
            try { retriever?.release() } catch (_: Throwable) {}
        }
    }

    private fun remuxTrimAndOptionalMute(
        inputFile: File,
        outputFile: File,
        startMs: Long,
        endMs: Long,
        muteAudio: Boolean,
        cancelFlag: AtomicBoolean
    ): Boolean {
        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        try {
            extractor.setDataSource(inputFile.absolutePath)
            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val (_, _, rot) = getVideoMetadata(inputFile)
            if (rot != 0) muxer.setOrientationHint(rot)

            val trackMap = HashMap<Int, Int>()
            var bufferSize = 1024 * 1024
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
                val keep = mime.startsWith("video/") || (!muteAudio && mime.startsWith("audio/"))
                if (keep) {
                    extractor.selectTrack(i)
                    trackMap[i] = muxer.addTrack(format)
                    if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                        bufferSize = max(bufferSize, format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE))
                    }
                }
            }
            if (trackMap.isEmpty()) return false

            val buffer = ByteBuffer.allocateDirect(bufferSize)
            muxer.start()

            val startUs = max(0L, startMs) * 1000L
            val endUs = if (endMs > 0L) endMs * 1000L else Long.MAX_VALUE
            extractor.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)

            var basePtsUs = -1L
            val info = MediaCodec.BufferInfo()
            while (true) {
                if (cancelFlag.get()) return false
                info.offset = 0
                info.size = extractor.readSampleData(buffer, 0)
                if (info.size < 0) break

                val sampleTime = extractor.sampleTime
                if (sampleTime > endUs) break

                val srcTrack = extractor.sampleTrackIndex
                val dstTrack = trackMap[srcTrack]
                if (dstTrack != null) {
                    if (basePtsUs < 0L) basePtsUs = sampleTime
                    info.presentationTimeUs = max(0L, sampleTime - basePtsUs)
                    info.flags = if ((extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                        MediaCodec.BUFFER_FLAG_KEY_FRAME
                    } else 0
                    muxer.writeSampleData(dstTrack, buffer, info)
                }
                extractor.advance()
            }
            return true
        } catch (t: Throwable) {
            Log.e(TAG, "Fast remux failed", t)
            return false
        } finally {
            try { muxer?.stop() } catch (_: Throwable) {}
            try { muxer?.release() } catch (_: Throwable) {}
            try { extractor.release() } catch (_: Throwable) {}
        }
    }

    private fun transcodeWithGl(inputFile: File, req: ExportRequest): Boolean {
        val (metaW, metaH, _) = getVideoMetadata(inputFile)
        val dispW = if (req.sourceDisplayWidth > 0) req.sourceDisplayWidth else metaW
        val dispH = if (req.sourceDisplayHeight > 0) req.sourceDisplayHeight else metaH

        val maxDim = if (req.isHdQuality) 1920 else 960
        val region = req.outputRegionInView
        val (outW, outH) = if (region != null && region.width() >= 16f && region.height() >= 16f) {
            computeEvenOutputSize(region.width(), region.height(), maxDim)
        } else {
            computeEvenOutputSize(dispW.toFloat(), dispH.toFloat(), maxDim)
        }

        val extractor = MediaExtractor()
        var decoder: MediaCodec? = null
        var encoder: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var eglHelper: EglTranscodeSurface? = null
        var decoderOutputSurface: Surface? = null
        var decoderSurfaceTexture: SurfaceTexture? = null

        try {
            extractor.setDataSource(inputFile.absolutePath)
            var videoTrackIndex = -1
            var audioTrackIndex = -1
            var videoFormat: MediaFormat? = null
            var audioFormat: MediaFormat? = null

            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("video/") && videoTrackIndex == -1) {
                    videoTrackIndex = i
                    videoFormat = fmt
                } else if (mime.startsWith("audio/") && audioTrackIndex == -1) {
                    audioTrackIndex = i
                    audioFormat = fmt
                }
            }
            if (videoTrackIndex == -1 || videoFormat == null) return false

            val videoMime = videoFormat.getString(MediaFormat.KEY_MIME) ?: "video/avc"
            val srcFrameRate = if (videoFormat.containsKey(MediaFormat.KEY_FRAME_RATE)) {
                videoFormat.getInteger(MediaFormat.KEY_FRAME_RATE).coerceIn(15, 60)
            } else 30

            val bitrate = if (req.isHdQuality) {
                (outW * outH * 4.2f).toInt().coerceIn(2_500_000, 10_000_000)
            } else {
                (outW * outH * 2.2f).toInt().coerceIn(900_000, 3_500_000)
            }

            val encFormat = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, outW, outH).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, bitrate)
                setInteger(MediaFormat.KEY_FRAME_RATE, srcFrameRate)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }

            encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            encoder.configure(encFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val encoderInputSurface = encoder.createInputSurface()
            encoder.start()

            eglHelper = EglTranscodeSurface(
                outputSurface = encoderInputSurface,
                outW = outW,
                outH = outH,
                sourceDisplayW = dispW,
                sourceDisplayH = dispH,
                viewW = req.viewWidth,
                viewH = req.viewHeight,
                displayMatrix = req.displayMatrix,
                outputRegionInView = region,
                colorMatrix = req.colorMatrix,
                drawingBitmap = req.drawingBitmap
            )
            eglHelper.makeCurrent()
            val oesTexId = eglHelper.initGl()
            decoderSurfaceTexture = SurfaceTexture(oesTexId)
            decoderOutputSurface = Surface(decoderSurfaceTexture)

            val frameSync = FrameSync(decoderSurfaceTexture)
            decoderSurfaceTexture.setOnFrameAvailableListener(frameSync)

            decoder = MediaCodec.createDecoderByType(videoMime)
            decoder.configure(videoFormat, decoderOutputSurface, null, 0)
            decoder.start()

            muxer = MediaMuxer(req.outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

            val startUs = max(0L, req.trimStartMs) * 1000L
            val endUs = if (req.trimEndMs > 0L) req.trimEndMs * 1000L else Long.MAX_VALUE
            val clipDurationUs = max(1L, if (endUs < Long.MAX_VALUE) (endUs - startUs) else (req.totalDurationMs * 1000L - startUs))
            val speed = req.speed.coerceIn(0.25f, 4.0f)

            extractor.selectTrack(videoTrackIndex)
            if (startUs > 0L) {
                extractor.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            }

            var muxerVideoTrack = -1
            var muxerAudioTrack = -1
            var muxerStarted = false

            // Audio is kept when !isMuted && speed == 1.0f; for speed != 1.0f we also mux a separate audio pass or skip cleanly if unsupported
            val keepDirectAudio = !req.isMuted && audioTrackIndex != -1 && audioFormat != null && abs(speed - 1.0f) < 0.01f

            val decInfo = MediaCodec.BufferInfo()
            val encInfo = MediaCodec.BufferInfo()
            var inputDone = false
            var decoderDone = false
            var encoderDone = false
            var firstDecodedUs = -1L

            req.onProgress(5, "Кодирование видео…")

            while (!encoderDone) {
                if (req.cancelFlag.get()) return false

                if (!inputDone) {
                    val inIdx = decoder.dequeueInputBuffer(TIMEOUT_US)
                    if (inIdx >= 0) {
                        val inBuf = decoder.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            val sampleSize = extractor.readSampleData(inBuf, 0)
                            val sampleTime = extractor.sampleTime
                            if (sampleSize < 0 || sampleTime > endUs) {
                                decoder.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                decoder.queueInputBuffer(inIdx, 0, sampleSize, sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }
                }

                var decoderOutputAvailable = true
                while (decoderOutputAvailable) {
                    val outIdx = decoder.dequeueOutputBuffer(decInfo, TIMEOUT_US)
                    if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER) {
                        decoderOutputAvailable = false
                    } else if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        // Ignore
                    } else if (outIdx >= 0) {
                        val doRender = decInfo.size != 0 && decInfo.presentationTimeUs >= startUs
                        if ((decInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            decoder.releaseOutputBuffer(outIdx, false)
                            encoder.signalEndOfInputStream()
                            decoderDone = true
                            decoderOutputAvailable = false
                        } else if (doRender) {
                            if (firstDecodedUs < 0L) firstDecodedUs = decInfo.presentationTimeUs
                            decoder.releaseOutputBuffer(outIdx, true)
                            if (frameSync.awaitNewImage()) {
                                eglHelper.drawFrame(decoderSurfaceTexture)
                                val relPtsUs = max(0L, decInfo.presentationTimeUs - firstDecodedUs)
                                val scaledPtsUs = (relPtsUs.toDouble() / speed.toDouble()).toLong()
                                eglHelper.setPresentationTime(scaledPtsUs * 1000L)
                                eglHelper.swapBuffers()

                                val pct = ((relPtsUs.toDouble() / clipDurationUs.toDouble()) * 85.0).toInt().coerceIn(5, 88)
                                req.onProgress(pct, "Кодирование видео…")
                            }
                        } else {
                            decoder.releaseOutputBuffer(outIdx, false)
                        }
                    }
                }

                // Drain encoder
                while (true) {
                    val encIdx = encoder.dequeueOutputBuffer(encInfo, TIMEOUT_US)
                    if (encIdx == MediaCodec.INFO_TRY_AGAIN_LATER) {
                        break
                    } else if (encIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        if (!muxerStarted) {
                            muxerVideoTrack = muxer.addTrack(encoder.outputFormat)
                            if (keepDirectAudio) {
                                muxerAudioTrack = muxer.addTrack(audioFormat)
                            }
                            muxer.start()
                            muxerStarted = true
                        }
                    } else if (encIdx >= 0) {
                        val encodedData = encoder.getOutputBuffer(encIdx)
                        if ((encInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                            encInfo.size = 0
                        }
                        if (encInfo.size > 0 && muxerStarted && encodedData != null) {
                            encodedData.position(encInfo.offset)
                            encodedData.limit(encInfo.offset + encInfo.size)
                            muxer.writeSampleData(muxerVideoTrack, encodedData, encInfo)
                        }
                        encoder.releaseOutputBuffer(encIdx, false)
                        if ((encInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            encoderDone = true
                            break
                        }
                    }
                }

                if (decoderDone && !encoderDone) {
                    // Continue draining encoder until EOS arrives
                    continue
                }
            }

            if (keepDirectAudio && muxerStarted && muxerAudioTrack != -1) {
                req.onProgress(92, "Сведение аудио…")
                copyAudioSamples(inputFile, audioTrackIndex, muxer, muxerAudioTrack, startUs, endUs, req.cancelFlag)
            }

            if (req.cancelFlag.get()) return false

            // Close current video-only muxer before optional speed-adjusted audio merge
            if (!req.isMuted && audioTrackIndex != -1 && abs(speed - 1.0f) >= 0.01f) {
                try { muxer.stop() } catch (_: Throwable) {}
                try { muxer.release() } catch (_: Throwable) {}
                muxer = null

                req.onProgress(92, "Обработка скорости звука…")
                mergeSpeedScaledAudioIfPossible(
                    sourceVideoFile = inputFile,
                    encodedVideoOnlyFile = req.outputFile,
                    startUs = startUs,
                    endUs = endUs,
                    speed = speed,
                    cancelFlag = req.cancelFlag
                )
            }

            req.onProgress(100, "Готово")
            return req.outputFile.exists() && req.outputFile.length() > 0L
        } catch (t: Throwable) {
            Log.e(TAG, "GL transcode failed", t)
            return false
        } finally {
            try { decoder?.stop() } catch (_: Throwable) {}
            try { decoder?.release() } catch (_: Throwable) {}
            try { encoder?.stop() } catch (_: Throwable) {}
            try { encoder?.release() } catch (_: Throwable) {}
            try { decoderOutputSurface?.release() } catch (_: Throwable) {}
            try { decoderSurfaceTexture?.release() } catch (_: Throwable) {}
            try { eglHelper?.release() } catch (_: Throwable) {}
            try { muxer?.stop() } catch (_: Throwable) {}
            try { muxer?.release() } catch (_: Throwable) {}
            try { extractor.release() } catch (_: Throwable) {}
        }
    }

    private fun copyAudioSamples(
        inputFile: File,
        audioTrackIndex: Int,
        muxer: MediaMuxer,
        muxerAudioTrack: Int,
        startUs: Long,
        endUs: Long,
        cancelFlag: AtomicBoolean
    ) {
        val audioExtractor = MediaExtractor()
        try {
            audioExtractor.setDataSource(inputFile.absolutePath)
            audioExtractor.selectTrack(audioTrackIndex)
            if (startUs > 0L) {
                audioExtractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
            }
            val buf = ByteBuffer.allocateDirect(512 * 1024)
            val info = MediaCodec.BufferInfo()
            var firstPts = -1L
            while (true) {
                if (cancelFlag.get()) break
                info.offset = 0
                info.size = audioExtractor.readSampleData(buf, 0)
                if (info.size < 0) break
                val t = audioExtractor.sampleTime
                if (t > endUs) break
                if (t >= startUs) {
                    if (firstPts < 0L) firstPts = t
                    info.presentationTimeUs = max(0L, t - firstPts)
                    info.flags = if ((audioExtractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                        MediaCodec.BUFFER_FLAG_KEY_FRAME
                    } else 0
                    muxer.writeSampleData(muxerAudioTrack, buf, info)
                }
                audioExtractor.advance()
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to copy direct audio track", t)
        } finally {
            try { audioExtractor.release() } catch (_: Throwable) {}
        }
    }

    private fun mergeSpeedScaledAudioIfPossible(
        sourceVideoFile: File,
        encodedVideoOnlyFile: File,
        startUs: Long,
        endUs: Long,
        speed: Float,
        cancelFlag: AtomicBoolean
    ) {
        val tempMerged = File(encodedVideoOnlyFile.parentFile, "tmp_merged_${System.currentTimeMillis()}.mp4")
        val srcExt = MediaExtractor()
        val vidExt = MediaExtractor()
        var dec: MediaCodec? = null
        var enc: MediaCodec? = null
        var muxer: MediaMuxer? = null

        try {
            srcExt.setDataSource(sourceVideoFile.absolutePath)
            var audioIdx = -1
            var audioFmt: MediaFormat? = null
            for (i in 0 until srcExt.trackCount) {
                val fmt = srcExt.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: ""
                if (mime.startsWith("audio/")) {
                    audioIdx = i
                    audioFmt = fmt
                    break
                }
            }
            if (audioIdx == -1 || audioFmt == null) return

            val sampleRate = audioFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            val channels = audioFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            val audioMime = audioFmt.getString(MediaFormat.KEY_MIME) ?: return

            // Decode PCM
            srcExt.selectTrack(audioIdx)
            if (startUs > 0L) srcExt.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)

            dec = MediaCodec.createDecoderByType(audioMime)
            dec.configure(audioFmt, null, null, 0)
            dec.start()

            val pcmChunks = ArrayList<ShortArray>()
            val info = MediaCodec.BufferInfo()
            var inDone = false
            var outDone = false
            while (!outDone) {
                if (cancelFlag.get()) return
                if (!inDone) {
                    val inIdx = dec.dequeueInputBuffer(TIMEOUT_US)
                    if (inIdx >= 0) {
                        val buf = dec.getInputBuffer(inIdx)
                        if (buf != null) {
                            val sz = srcExt.readSampleData(buf, 0)
                            val pts = srcExt.sampleTime
                            if (sz < 0 || pts > endUs) {
                                dec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inDone = true
                            } else {
                                dec.queueInputBuffer(inIdx, 0, sz, pts, 0)
                                srcExt.advance()
                            }
                        }
                    }
                }
                val outIdx = dec.dequeueOutputBuffer(info, TIMEOUT_US)
                if (outIdx >= 0) {
                    val outBuf = dec.getOutputBuffer(outIdx)
                    if (outBuf != null && info.size > 0 && info.presentationTimeUs >= startUs) {
                        outBuf.position(info.offset)
                        outBuf.limit(info.offset + info.size)
                        val shorts = ShortArray(info.size / 2)
                        outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(shorts)
                        pcmChunks.add(shorts)
                    }
                    dec.releaseOutputBuffer(outIdx, false)
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        outDone = true
                    }
                }
            }
            dec.stop()
            dec.release()
            dec = null

            val totalSamples = pcmChunks.sumOf { it.size }
            if (totalSamples < channels * 16) return

            val allPcm = ShortArray(totalSamples)
            var offset = 0
            for (c in pcmChunks) {
                System.arraycopy(c, 0, allPcm, offset, c.size)
                offset += c.size
            }

            // Linear time-scale resampling per channel
            val inFrames = allPcm.size / channels
            val outFrames = max(1, (inFrames / speed.toDouble()).toInt())
            val resampled = ShortArray(outFrames * channels)
            for (f in 0 until outFrames) {
                val srcPos = min((inFrames - 1).toDouble(), f * speed.toDouble())
                val i0 = srcPos.toInt()
                val i1 = min(inFrames - 1, i0 + 1)
                val frac = srcPos - i0
                for (ch in 0 until channels) {
                    val s0 = allPcm[i0 * channels + ch].toDouble()
                    val s1 = allPcm[i1 * channels + ch].toDouble()
                    resampled[f * channels + ch] = (s0 + (s1 - s0) * frac).roundToInt().coerceIn(-32768, 32767).toShort()
                }
            }

            // Setup Video + New AAC Audio Muxer
            vidExt.setDataSource(encodedVideoOnlyFile.absolutePath)
            var vidTrack = -1
            var vidFmt: MediaFormat? = null
            for (i in 0 until vidExt.trackCount) {
                val fmt = vidExt.getTrackFormat(i)
                if ((fmt.getString(MediaFormat.KEY_MIME) ?: "").startsWith("video/")) {
                    vidTrack = i
                    vidFmt = fmt
                    break
                }
            }
            if (vidTrack == -1 || vidFmt == null) return

            val aacFmt = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, sampleRate, channels).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, 128_000)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
            }
            enc = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
            enc.configure(aacFmt, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            enc.start()

            muxer = MediaMuxer(tempMerged.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val muxVid = muxer.addTrack(vidFmt)

            // Encode resampled PCM -> AAC packets first while waiting for OUTPUT_FORMAT_CHANGED
            val aacPackets = ArrayList<Pair<ByteArray, MediaCodec.BufferInfo>>()
            var pcmIdx = 0
            var encInDone = false
            var encOutDone = false
            val encInfo = MediaCodec.BufferInfo()
            var encodedAudioFormat: MediaFormat? = null

            while (!encOutDone) {
                if (cancelFlag.get()) return
                if (!encInDone) {
                    val inIdx = enc.dequeueInputBuffer(TIMEOUT_US)
                    if (inIdx >= 0) {
                        val inBuf = enc.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            inBuf.clear()
                            if (pcmIdx >= resampled.size) {
                                enc.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                encInDone = true
                            } else {
                                val maxShorts = min(inBuf.remaining() / 2, resampled.size - pcmIdx)
                                val ptsUs = ((pcmIdx / channels).toLong() * 1_000_000L) / sampleRate.toLong()
                                val sb = inBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                                sb.put(resampled, pcmIdx, maxShorts)
                                pcmIdx += maxShorts
                                enc.queueInputBuffer(inIdx, 0, maxShorts * 2, ptsUs, 0)
                            }
                        }
                    }
                }
                val outIdx = enc.dequeueOutputBuffer(encInfo, TIMEOUT_US)
                if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    encodedAudioFormat = enc.outputFormat
                } else if (outIdx >= 0) {
                    val outBuf = enc.getOutputBuffer(outIdx)
                    if ((encInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && encInfo.size > 0 && outBuf != null) {
                        val bytes = ByteArray(encInfo.size)
                        outBuf.position(encInfo.offset)
                        outBuf.get(bytes)
                        val copyInfo = MediaCodec.BufferInfo().apply {
                            set(0, bytes.size, encInfo.presentationTimeUs, encInfo.flags)
                        }
                        aacPackets.add(bytes to copyInfo)
                    }
                    enc.releaseOutputBuffer(outIdx, false)
                    if ((encInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        encOutDone = true
                    }
                }
            }

            if (encodedAudioFormat == null || aacPackets.isEmpty()) return
            val muxAud = muxer.addTrack(encodedAudioFormat)
            muxer.start()

            // Write video track
            vidExt.selectTrack(vidTrack)
            val vBuf = ByteBuffer.allocateDirect(1024 * 1024)
            val vInfo = MediaCodec.BufferInfo()
            while (true) {
                vInfo.offset = 0
                vInfo.size = vidExt.readSampleData(vBuf, 0)
                if (vInfo.size < 0) break
                vInfo.presentationTimeUs = vidExt.sampleTime
                vInfo.flags = if ((vidExt.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0
                muxer.writeSampleData(muxVid, vBuf, vInfo)
                vidExt.advance()
            }

            // Write audio packets
            for ((bytes, aInfo) in aacPackets) {
                muxer.writeSampleData(muxAud, ByteBuffer.wrap(bytes), aInfo)
            }

            muxer.stop()
            muxer.release()
            muxer = null

            if (tempMerged.exists() && tempMerged.length() > 0L) {
                tempMerged.copyTo(encodedVideoOnlyFile, overwrite = true)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Speed-scaled audio merge skipped", t)
        } finally {
            try { dec?.stop() } catch (_: Throwable) {}
            try { dec?.release() } catch (_: Throwable) {}
            try { enc?.stop() } catch (_: Throwable) {}
            try { enc?.release() } catch (_: Throwable) {}
            try { muxer?.stop() } catch (_: Throwable) {}
            try { muxer?.release() } catch (_: Throwable) {}
            try { srcExt.release() } catch (_: Throwable) {}
            try { vidExt.release() } catch (_: Throwable) {}
            if (tempMerged.exists()) try { tempMerged.delete() } catch (_: Throwable) {}
        }
    }

    private fun computeEvenOutputSize(width: Float, height: Float, maxDim: Int): Pair<Int, Int> {
        val w = max(16f, width)
        val h = max(16f, height)
        val scale = min(1f, maxDim.toFloat() / max(w, h))
        var outW = (w * scale).roundToInt().coerceAtLeast(64)
        var outH = (h * scale).roundToInt().coerceAtLeast(64)
        if (outW % 2 != 0) outW -= 1
        if (outH % 2 != 0) outH -= 1
        return max(64, outW) to max(64, outH)
    }

    private class FrameSync(private val st: SurfaceTexture) : SurfaceTexture.OnFrameAvailableListener {
        private val lock = Any()
        private var available = false

        override fun onFrameAvailable(surfaceTexture: SurfaceTexture?) {
            synchronized(lock) {
                available = true
                (lock as Object).notifyAll()
            }
        }

        fun awaitNewImage(timeoutMs: Long = 1200L): Boolean {
            synchronized(lock) {
                val deadline = System.currentTimeMillis() + timeoutMs
                while (!available) {
                    val left = deadline - System.currentTimeMillis()
                    if (left <= 0L) return false
                    try {
                        (lock as Object).wait(left)
                    } catch (_: InterruptedException) {
                        return false
                    }
                }
                available = false
            }
            st.updateTexImage()
            return true
        }
    }

    private class EglTranscodeSurface(
        outputSurface: Surface,
        private val outW: Int,
        private val outH: Int,
        private val sourceDisplayW: Int,
        private val sourceDisplayH: Int,
        private val viewW: Int,
        private val viewH: Int,
        private val displayMatrix: Matrix,
        private val outputRegionInView: RectF?,
        colorMatrix: ColorMatrix,
        private val drawingBitmap: Bitmap?
    ) {
        private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
        private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
        private var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE

        private var videoProgram = 0
        private var oesTexId = 0
        private var overlayProgram = 0
        private var overlayTexId = 0

        private val stMatrix = FloatArray(16)
        private val colorMat4 = FloatArray(16)
        private val colorOffset = FloatArray(4)

        private val videoVertexData = FloatArray(16)
        private val videoVertexBuffer: FloatBuffer = ByteBuffer.allocateDirect(16 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        private var overlayVertexBuffer: FloatBuffer? = null

        private var vaPos = -1
        private var vaTex = -1
        private var vuStMat = -1
        private var vuTex = -1
        private var vuColorMat = -1
        private var vuColorOff = -1

        private var oaPos = -1
        private var oaTex = -1
        private var ouTex = -1

        init {
            eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            val version = IntArray(2)
            EGL14.eglInitialize(eglDisplay, version, 0, version, 1)

            val attribList = intArrayOf(
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                0x3142, 1, // EGL_RECORDABLE_ANDROID
                EGL14.EGL_NONE
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val numConfigs = IntArray(1)
            EGL14.eglChooseConfig(eglDisplay, attribList, 0, configs, 0, 1, numConfigs, 0)

            val ctxAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
            eglContext = EGL14.eglCreateContext(eglDisplay, configs[0], EGL14.EGL_NO_CONTEXT, ctxAttribs, 0)

            val surfAttribs = intArrayOf(EGL14.EGL_NONE)
            eglSurface = EGL14.eglCreateWindowSurface(eglDisplay, configs[0], outputSurface, surfAttribs, 0)

            val a = colorMatrix.array
            colorMat4[0] = a[0];  colorMat4[4] = a[1];  colorMat4[8] = a[2];   colorMat4[12] = a[3]
            colorMat4[1] = a[5];  colorMat4[5] = a[6];  colorMat4[9] = a[7];   colorMat4[13] = a[8]
            colorMat4[2] = a[10]; colorMat4[6] = a[11]; colorMat4[10] = a[12]; colorMat4[14] = a[13]
            colorMat4[3] = a[15]; colorMat4[7] = a[16]; colorMat4[11] = a[17]; colorMat4[15] = a[18]
            colorOffset[0] = a[4] / 255f
            colorOffset[1] = a[9] / 255f
            colorOffset[2] = a[14] / 255f
            colorOffset[3] = a[19] / 255f

            computeVertices()
        }

        private fun computeVertices() {
            val reg = outputRegionInView
            if (reg != null && reg.width() > 1f && reg.height() > 1f && viewW > 0 && viewH > 0) {
                val sw = sourceDisplayW.toFloat()
                val sh = sourceDisplayH.toFloat()
                val pts = floatArrayOf(0f, sh, sw, sh, 0f, 0f, sw, 0f)
                displayMatrix.mapPoints(pts)

                fun nx(vx: Float) = ((vx - reg.left) / reg.width()) * 2f - 1f
                fun ny(vy: Float) = 1f - ((vy - reg.top) / reg.height()) * 2f

                // BL, BR, TL, TR
                videoVertexData[0] = nx(pts[0]); videoVertexData[1] = ny(pts[1]); videoVertexData[2] = 0f; videoVertexData[3] = 0f
                videoVertexData[4] = nx(pts[2]); videoVertexData[5] = ny(pts[3]); videoVertexData[6] = 1f; videoVertexData[7] = 0f
                videoVertexData[8] = nx(pts[4]); videoVertexData[9] = ny(pts[5]); videoVertexData[10] = 0f; videoVertexData[11] = 1f
                videoVertexData[12] = nx(pts[6]); videoVertexData[13] = ny(pts[7]); videoVertexData[14] = 1f; videoVertexData[15] = 1f

                if (drawingBitmap != null) {
                    val vw = viewW.toFloat()
                    val vh = viewH.toFloat()
                    // Android Bitmap row 0 is top -> tex v=0 at top, v=1 at bottom
                    val ov = floatArrayOf(
                        nx(0f), ny(vh), 0f, 1f,
                        nx(vw), ny(vh), 1f, 1f,
                        nx(0f), ny(0f), 0f, 0f,
                        nx(vw), ny(0f), 1f, 0f
                    )
                    overlayVertexBuffer = ByteBuffer.allocateDirect(ov.size * 4)
                        .order(ByteOrder.nativeOrder())
                        .asFloatBuffer()
                        .apply { put(ov); position(0) }
                }
            } else {
                // Full-frame identity mapping
                val full = floatArrayOf(
                    -1f, -1f, 0f, 0f,
                    1f, -1f, 1f, 0f,
                    -1f, 1f, 0f, 1f,
                    1f, 1f, 1f, 1f
                )
                System.arraycopy(full, 0, videoVertexData, 0, 16)
                if (drawingBitmap != null) {
                    val ov = floatArrayOf(
                        -1f, -1f, 0f, 1f,
                        1f, -1f, 1f, 1f,
                        -1f, 1f, 0f, 0f,
                        1f, 1f, 1f, 0f
                    )
                    overlayVertexBuffer = ByteBuffer.allocateDirect(ov.size * 4)
                        .order(ByteOrder.nativeOrder())
                        .asFloatBuffer()
                        .apply { put(ov); position(0) }
                }
            }
            videoVertexBuffer.position(0)
            videoVertexBuffer.put(videoVertexData)
            videoVertexBuffer.position(0)
        }

        fun makeCurrent() {
            EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)
        }

        fun initGl(): Int {
            val vs = """
                attribute vec4 aPosition;
                attribute vec4 aTexCoord;
                uniform mat4 uStMatrix;
                varying vec2 vTexCoord;
                void main() {
                    gl_Position = aPosition;
                    vTexCoord = (uStMatrix * aTexCoord).xy;
                }
            """.trimIndent()
            val fs = """
                #extension GL_OES_EGL_image_external : require
                precision mediump float;
                varying vec2 vTexCoord;
                uniform samplerExternalOES uTexture;
                uniform mat4 uColorMat;
                uniform vec4 uColorOffset;
                void main() {
                    vec4 c = texture2D(uTexture, vTexCoord);
                    gl_FragColor = clamp(uColorMat * c + uColorOffset, 0.0, 1.0);
                }
            """.trimIndent()

            videoProgram = createProgram(vs, fs)
            vaPos = GLES20.glGetAttribLocation(videoProgram, "aPosition")
            vaTex = GLES20.glGetAttribLocation(videoProgram, "aTexCoord")
            vuStMat = GLES20.glGetUniformLocation(videoProgram, "uStMatrix")
            vuTex = GLES20.glGetUniformLocation(videoProgram, "uTexture")
            vuColorMat = GLES20.glGetUniformLocation(videoProgram, "uColorMat")
            vuColorOff = GLES20.glGetUniformLocation(videoProgram, "uColorOffset")

            val tex = IntArray(1)
            GLES20.glGenTextures(1, tex, 0)
            oesTexId = tex[0]
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTexId)
            GLES20.glTexParameterf(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR.toFloat())
            GLES20.glTexParameterf(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR.toFloat())
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)

            if (drawingBitmap != null && !drawingBitmap.isRecycled) {
                val ovs = """
                    attribute vec4 aPosition;
                    attribute vec2 aTexCoord;
                    varying vec2 vTexCoord;
                    void main() {
                        gl_Position = aPosition;
                        vTexCoord = aTexCoord;
                    }
                """.trimIndent()
                val ofs = """
                    precision mediump float;
                    varying vec2 vTexCoord;
                    uniform sampler2D uTexture;
                    void main() {
                        gl_FragColor = texture2D(uTexture, vTexCoord);
                    }
                """.trimIndent()
                overlayProgram = createProgram(ovs, ofs)
                oaPos = GLES20.glGetAttribLocation(overlayProgram, "aPosition")
                oaTex = GLES20.glGetAttribLocation(overlayProgram, "aTexCoord")
                ouTex = GLES20.glGetUniformLocation(overlayProgram, "uTexture")

                val oTex = IntArray(1)
                GLES20.glGenTextures(1, oTex, 0)
                overlayTexId = oTex[0]
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, overlayTexId)
                GLES20.glTexParameterf(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR.toFloat())
                GLES20.glTexParameterf(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR.toFloat())
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
                GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, drawingBitmap, 0)
            }

            GLES20.glViewport(0, 0, outW, outH)
            return oesTexId
        }

        fun drawFrame(st: SurfaceTexture) {
            st.getTransformMatrix(stMatrix)
            GLES20.glClearColor(0.043f, 0.059f, 0.090f, 1.0f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)

            GLES20.glDisable(GLES20.GL_BLEND)
            GLES20.glUseProgram(videoProgram)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTexId)
            GLES20.glUniform1i(vuTex, 0)
            GLES20.glUniformMatrix4fv(vuStMat, 1, false, stMatrix, 0)
            GLES20.glUniformMatrix4fv(vuColorMat, 1, false, colorMat4, 0)
            GLES20.glUniform4fv(vuColorOff, 1, colorOffset, 0)

            videoVertexBuffer.position(0)
            GLES20.glEnableVertexAttribArray(vaPos)
            GLES20.glVertexAttribPointer(vaPos, 2, GLES20.GL_FLOAT, false, 16, videoVertexBuffer)

            videoVertexBuffer.position(2)
            GLES20.glEnableVertexAttribArray(vaTex)
            GLES20.glVertexAttribPointer(vaTex, 2, GLES20.GL_FLOAT, false, 16, videoVertexBuffer)

            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            GLES20.glDisableVertexAttribArray(vaPos)
            GLES20.glDisableVertexAttribArray(vaTex)

            val ovBuf = overlayVertexBuffer
            if (overlayProgram != 0 && overlayTexId != 0 && ovBuf != null) {
                GLES20.glEnable(GLES20.GL_BLEND)
                GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
                GLES20.glUseProgram(overlayProgram)
                GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, overlayTexId)
                GLES20.glUniform1i(ouTex, 0)

                ovBuf.position(0)
                GLES20.glEnableVertexAttribArray(oaPos)
                GLES20.glVertexAttribPointer(oaPos, 2, GLES20.GL_FLOAT, false, 16, ovBuf)

                ovBuf.position(2)
                GLES20.glEnableVertexAttribArray(oaTex)
                GLES20.glVertexAttribPointer(oaTex, 2, GLES20.GL_FLOAT, false, 16, ovBuf)

                GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
                GLES20.glDisableVertexAttribArray(oaPos)
                GLES20.glDisableVertexAttribArray(oaTex)
                GLES20.glDisable(GLES20.GL_BLEND)
            }
        }

        fun setPresentationTime(nsecs: Long) {
            EGLExt.eglPresentationTimeANDROID(eglDisplay, eglSurface, nsecs)
        }

        fun swapBuffers() {
            EGL14.eglSwapBuffers(eglDisplay, eglSurface)
        }

        fun release() {
            if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
                EGL14.eglMakeCurrent(eglDisplay, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                if (oesTexId != 0) try { GLES20.glDeleteTextures(1, intArrayOf(oesTexId), 0) } catch (_: Throwable) {}
                if (overlayTexId != 0) try { GLES20.glDeleteTextures(1, intArrayOf(overlayTexId), 0) } catch (_: Throwable) {}
                if (videoProgram != 0) try { GLES20.glDeleteProgram(videoProgram) } catch (_: Throwable) {}
                if (overlayProgram != 0) try { GLES20.glDeleteProgram(overlayProgram) } catch (_: Throwable) {}
                EGL14.eglDestroySurface(eglDisplay, eglSurface)
                EGL14.eglDestroyContext(eglDisplay, eglContext)
                EGL14.eglReleaseThread()
                EGL14.eglTerminate(eglDisplay)
            }
            eglDisplay = EGL14.EGL_NO_DISPLAY
            eglContext = EGL14.EGL_NO_CONTEXT
            eglSurface = EGL14.EGL_NO_SURFACE
        }

        private fun createProgram(vs: String, fs: String): Int {
            val v = GLES20.glCreateShader(GLES20.GL_VERTEX_SHADER).also {
                GLES20.glShaderSource(it, vs); GLES20.glCompileShader(it)
            }
            val f = GLES20.glCreateShader(GLES20.GL_FRAGMENT_SHADER).also {
                GLES20.glShaderSource(it, fs); GLES20.glCompileShader(it)
            }
            return GLES20.glCreateProgram().also {
                GLES20.glAttachShader(it, v)
                GLES20.glAttachShader(it, f)
                GLES20.glLinkProgram(it)
            }
        }
    }
}
