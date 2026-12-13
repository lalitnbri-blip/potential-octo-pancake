package com.example.dynamicnotch;

import android.accessibilityservice.AccessibilityService;
import android.content.ComponentName;
import android.content.Context;
import android.graphics.PixelFormat;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Handler;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.animation.OvershootInterpolator;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import java.util.List;
import java.util.Random;

public class NotchAccessibilityService extends AccessibilityService {

    private WindowManager windowManager;
    private View notchView;
    private int tomTapCount = 0;
    private int bobStep = 0;
    private boolean showingSpeech = false;

    private final Handler speechHandler = new Handler();
    private final Handler liveUpdateHandler = new Handler();
    private final String[] tomReactions = {"Meow!", "Purr~", "Hey!", "Jamming!", "Mrrp!"};
    private final Random random = new Random();

    private ImageView ivChibiTom;
    private TextView tvWifi;
    private ImageButton btnPlayPause;

    private final Runnable liveUpdateRunnable = new Runnable() {
        @Override
        public void run() {
            boolean isPlaying = isMusicPlaying();
            if (isPlaying && ivChibiTom != null) {
                bobStep++;
                float tilt = (bobStep % 2 == 0) ? 10f : -10f;
                ivChibiTom.animate()
                        .translationY(-3.0f)
                        .scaleX(1.12f)
                        .scaleY(0.92f)
                        .rotation(tilt)
                        .setDuration(180)
                        .withEndAction(new Runnable() {
                            @Override
                            public void run() {
                                if (ivChibiTom != null) {
                                    ivChibiTom.animate()
                                            .translationY(0f)
                                            .scaleX(1.0f)
                                            .scaleY(1.0f)
                                            .rotation(0f)
                                            .setDuration(200)
                                            .start();
                                }
                            }
                        }).start();
            }

            if (tvWifi != null && !showingSpeech) {
                tvWifi.setText(getConnectedWifiName());
            }
            if (btnPlayPause != null) {
                updatePlayPauseIcon(btnPlayPause);
            }

            liveUpdateHandler.postDelayed(this, 480);
        }
    };

    @Override
    public void onServiceConnected() {
        super.onServiceConnected();
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        notchView = LayoutInflater.from(this).inflate(R.layout.layout_notch, null);

        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE |
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN |
                        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
        );
        params.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        params.y = 8;

        setupUI();
        windowManager.addView(notchView, params);
        liveUpdateHandler.post(liveUpdateRunnable);
    }

    private void setupUI() {
        ivChibiTom = notchView.findViewById(R.id.iv_chibi_tom);
        tvWifi = notchView.findViewById(R.id.tv_wifi_name);
        ImageButton btnPrev = notchView.findViewById(R.id.btn_prev);
        btnPlayPause = notchView.findViewById(R.id.btn_play_pause);
        ImageButton btnNext = notchView.findViewById(R.id.btn_next);

        ivChibiTom.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                tomTapCount++;
                ivChibiTom.animate()
                        .scaleX(1.38f)
                        .scaleY(1.38f)
                        .rotation(tomTapCount % 2 == 0 ? 20f : -20f)
                        .setDuration(140)
                        .setInterpolator(new OvershootInterpolator())
                        .withEndAction(new Runnable() {
                            @Override
                            public void run() {
                                ivChibiTom.animate()
                                        .scaleX(1.0f)
                                        .scaleY(1.0f)
                                        .rotation(0f)
                                        .setDuration(180)
                                        .start();
                            }
                        }).start();

                showingSpeech = true;
                tvWifi.setText(tomReactions[random.nextInt(tomReactions.length)]);

                try {
                    ToneGenerator toneGen = new ToneGenerator(AudioManager.STREAM_MUSIC, 60);
                    toneGen.startTone(ToneGenerator.TONE_PROP_BEEP2, 100);
                } catch (Exception ignored) {}

                speechHandler.removeCallbacksAndMessages(null);
                speechHandler.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        showingSpeech = false;
                        tvWifi.setText(getConnectedWifiName());
                    }
                }, 1400);
            }
        });

        btnPrev.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                MediaController controller = getActiveMediaController();
                if (controller != null) controller.getTransportControls().skipToPrevious();
            }
        });

        btnNext.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                MediaController controller = getActiveMediaController();
                if (controller != null) controller.getTransportControls().skipToNext();
            }
        });

        btnPlayPause.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                MediaController controller = getActiveMediaController();
                if (controller == null) return;

                PlaybackState state = controller.getPlaybackState();
                if (state != null && state.getState() == PlaybackState.STATE_PLAYING) {
                    controller.getTransportControls().pause();
                    btnPlayPause.setImageResource(android.R.drawable.ic_media_play);
                } else {
                    controller.getTransportControls().play();
                    btnPlayPause.setImageResource(android.R.drawable.ic_media_pause);
                }
            }
        });

        tvWifi.setText(getConnectedWifiName());
    }

    private boolean isMusicPlaying() {
        AudioManager audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        if (audioManager != null && audioManager.isMusicActive()) {
            return true;
        }
        MediaController controller = getActiveMediaController();
        return controller != null &&
                controller.getPlaybackState() != null &&
                controller.getPlaybackState().getState() == PlaybackState.STATE_PLAYING;
    }

    private String getConnectedWifiName() {
        WifiManager wifiManager = (WifiManager) getApplicationContext().getSystemService(Context.WIFI_SERVICE);
        if (wifiManager == null) return "No Wi-Fi";
        WifiInfo info = wifiManager.getConnectionInfo();
        String ssid = (info != null && info.getSSID() != null) ? info.getSSID().replace(""", "") : "No Wi-Fi";
        return ssid.equals("<unknown ssid>") ? "Enable GPS" : ssid;
    }

    private MediaController getActiveMediaController() {
        MediaSessionManager manager = (MediaSessionManager) getSystemService(Context.MEDIA_SESSION_SERVICE);
        if (manager == null) return null;
        ComponentName componentName = new ComponentName(this, MediaNotificationListener.class);
        try {
            List<MediaController> controllers = manager.getActiveSessions(componentName);
            return controllers.isEmpty() ? null : controllers.get(0);
        } catch (SecurityException e) {
            return null;
        }
    }

    private void updatePlayPauseIcon(ImageButton btn) {
        btn.setImageResource(isMusicPlaying() ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play);
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {}

    @Override
    public void onInterrupt() {}

    @Override
    public void onDestroy() {
        super.onDestroy();
        liveUpdateHandler.removeCallbacksAndMessages(null);
        speechHandler.removeCallbacksAndMessages(null);
        if (notchView != null && windowManager != null) {
            windowManager.removeView(notchView);
        }
    }
}
