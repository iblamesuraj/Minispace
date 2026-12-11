package com.minispace.app

import android.net.Uri
import android.service.wallpaper.WallpaperService
import android.util.Log
import android.view.SurfaceHolder
import android.media.MediaPlayer
import java.io.IOException

class VideoWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine = VideoWallpaperEngine()

    private inner class VideoWallpaperEngine : Engine() {
        private var mediaPlayer: MediaPlayer? = null
        private var surfaceAvailable = false
        private var wallpaperVisible = false

        override fun onSurfaceCreated(holder: SurfaceHolder) {
            super.onSurfaceCreated(holder)
            surfaceAvailable = true
            startPlayback(holder)
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            surfaceAvailable = false
            releasePlayer()
            super.onSurfaceDestroyed(holder)
        }

        override fun onVisibilityChanged(visible: Boolean) {
            wallpaperVisible = visible
            if (visible && surfaceAvailable) {
                startPlayback(surfaceHolder)
            } else {
                releasePlayer()
            }
        }

        override fun onDestroy() {
            releasePlayer()
            super.onDestroy()
        }

        private fun startPlayback(holder: SurfaceHolder) {
            if (!wallpaperVisible || !surfaceAvailable || mediaPlayer != null) return
            val savedUri = getSharedPreferences("minispace", MODE_PRIVATE)
                .getString(MainActivity.VIDEO_URI_KEY, null)
            if (savedUri == null) {
                Log.w(TAG, "No video selected for the live wallpaper")
                return
            }

            val player = MediaPlayer()
            mediaPlayer = player
            player.isLooping = true
            player.setVolume(0f, 0f)
            player.setSurface(holder.surface)
            player.setVideoScalingMode(MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING)
            player.setOnPreparedListener { prepared ->
                if (mediaPlayer === prepared && wallpaperVisible) prepared.start()
            }
            player.setOnErrorListener { failedPlayer, what, extra ->
                Log.e(TAG, "Video playback failed: what=$what extra=$extra")
                if (mediaPlayer === failedPlayer) {
                    mediaPlayer = null
                    failedPlayer.release()
                }
                true
            }

            try {
                player.setDataSource(this@VideoWallpaperService, Uri.parse(savedUri))
                player.prepareAsync()
            } catch (error: IOException) {
                handlePlaybackSetupFailure(player, error)
            } catch (error: SecurityException) {
                handlePlaybackSetupFailure(player, error)
            } catch (error: IllegalArgumentException) {
                handlePlaybackSetupFailure(player, error)
            }
        }

        private fun handlePlaybackSetupFailure(player: MediaPlayer, error: Exception) {
            Log.e(TAG, "Couldn't open the selected wallpaper video", error)
            if (mediaPlayer === player) {
                mediaPlayer = null
                player.release()
            }
        }

        private fun releasePlayer() {
            mediaPlayer?.release()
            mediaPlayer = null
        }
    }

    companion object {
        private const val TAG = "MiniSpaceWallpaper"
    }
}
