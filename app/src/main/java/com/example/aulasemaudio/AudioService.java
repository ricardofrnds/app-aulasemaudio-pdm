package com.example.aulasemaudio;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.media.MediaPlayer;
import android.os.Binder;
import android.os.Build;
import android.os.IBinder;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;

public class AudioService extends Service {

    public static final String ACAO_REPRODUZIR = "com.example.aulasemaudio.REPRODUZIR";
    public static final String ACAO_ENCERRAR = "com.example.aulasemaudio.ENCERRAR";
    public static final String EXTRA_TITULO = "titulo";
    public static final String EXTRA_RECURSO = "recurso";

    private static final String CANAL = "canal_aulas";
    private static final int ID_NOTIFICACAO = 1;

    private final IBinder binder = new LocalBinder();
    private MediaPlayer player;
    private String tituloAtual;

    public class LocalBinder extends Binder {
        public AudioService getService() {
            return AudioService.this;
        }
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return binder;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null || intent.getAction() == null) {
            return START_NOT_STICKY;
        }

        if (ACAO_ENCERRAR.equals(intent.getAction())) {
            encerrar();
            return START_NOT_STICKY;
        }

        if (ACAO_REPRODUZIR.equals(intent.getAction())) {
            String titulo = intent.getStringExtra(EXTRA_TITULO);
            int recurso = intent.getIntExtra(EXTRA_RECURSO, 0);
            iniciar(titulo, recurso);
        }
        return START_NOT_STICKY;
    }

    private void iniciar(String titulo, int recurso) {
        criarCanal();

        if (player != null) {
            mostrarNotificacao(tituloAtual);
            return;
        }

        player = MediaPlayer.create(this, recurso);
        if (player == null) {
            mostrarNotificacao(titulo);
            encerrar();
            return;
        }

        tituloAtual = titulo;
        mostrarNotificacao(tituloAtual);
        player.setOnCompletionListener(mp -> encerrar());
        player.start();
    }

    private void mostrarNotificacao(String titulo) {
        Intent abrir = new Intent(this, MainActivity.class);
        abrir.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent abrirPi = PendingIntent.getActivity(
                this, 0, abrir, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        Intent parar = new Intent(this, AudioService.class);
        parar.setAction(ACAO_ENCERRAR);
        PendingIntent pararPi = PendingIntent.getService(
                this, 1, parar, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        Notification notificacao = new NotificationCompat.Builder(this, CANAL)
                .setSmallIcon(R.drawable.ic_headphones)
                .setContentTitle("Aulas em áudio")
                .setContentText("Reproduzindo: " + titulo)
                .setContentIntent(abrirPi)
                .addAction(0, "Encerrar", pararPi)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build();

        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(ID_NOTIFICACAO, notificacao, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
        } else {
            startForeground(ID_NOTIFICACAO, notificacao);
        }
    }

    private void criarCanal() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel canal = new NotificationChannel(
                    CANAL, "Reprodução de aulas", NotificationManager.IMPORTANCE_LOW);
            NotificationManager gerenciador = getSystemService(NotificationManager.class);
            gerenciador.createNotificationChannel(canal);
        }
    }

    public void encerrar() {
        if (player != null) {
            player.release();
            player = null;
        }
        tituloAtual = null;
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    public boolean estaTocando() {
        return player != null;
    }

    public String getTitulo() {
        return tituloAtual;
    }

    public int getPosicao() {
        return player != null ? player.getCurrentPosition() : 0;
    }

    public int getDuracao() {
        return player != null ? player.getDuration() : 0;
    }

    @Override
    public void onDestroy() {
        if (player != null) {
            player.release();
            player = null;
        }
        super.onDestroy();
    }
}