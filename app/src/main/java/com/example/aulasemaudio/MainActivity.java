package com.example.aulasemaudio;

import android.Manifest;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.graphics.Typeface;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;
import android.content.ServiceConnection;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<Aula> aulas = new ArrayList<>();

    private TextView cabecalho;
    private View corpo;
    private View painelSelecao;
    private View painelReproducao;
    private RadioGroup grupoAulas;
    private Button btnReproduzir;
    private Button btnEncerrar;
    private TextView tituloAtual;
    private TextView tempo;
    private ProgressBar barra;

    private AudioService servico;
    private boolean vinculado = false;

    private ActivityResultLauncher<String> pedidoNotificacao;

    private final ServiceConnection conexao = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName nome, IBinder binder) {
            servico = ((AudioService.LocalBinder) binder).getService();
            handler.removeCallbacks(atualizador);
            handler.post(atualizador);
        }

        @Override
        public void onServiceDisconnected(ComponentName nome) {
            servico = null;
        }
    };

    private final Runnable atualizador = new Runnable() {
        @Override
        public void run() {
            atualizarTela();
            handler.removeCallbacks(this);
            handler.postDelayed(this, 500);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        cabecalho = findViewById(R.id.cabecalho);
        corpo = findViewById(R.id.corpo);
        painelSelecao = findViewById(R.id.painelSelecao);
        painelReproducao = findViewById(R.id.painelReproducao);
        grupoAulas = findViewById(R.id.grupoAulas);
        btnReproduzir = findViewById(R.id.btnReproduzir);
        btnEncerrar = findViewById(R.id.btnEncerrar);
        tituloAtual = findViewById(R.id.tituloAtual);
        tempo = findViewById(R.id.tempo);
        barra = findViewById(R.id.barra);

        aplicarMargensDoSistema();

        pedidoNotificacao = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(), concedida -> { });
        pedirPermissaoDeNotificacao();

        aulas.add(new Aula("Como funcionam os Services no Android", R.raw.aula_services));
        aulas.add(new Aula("Como funcionam os BroadcastReceivers no Android", R.raw.aula_broadcastreceivers));
        montarLista();

        btnReproduzir.setOnClickListener(v -> reproduzir());
        btnEncerrar.setOnClickListener(v -> encerrar());
    }

    private void aplicarMargensDoSistema() {
        float d = getResources().getDisplayMetrics().density;
        int lateral = (int) (20 * d);
        int vertical = (int) (16 * d);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets b = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            cabecalho.setPadding(lateral + b.left, vertical + b.top, lateral + b.right, vertical);
            corpo.setPadding(lateral + b.left, lateral, lateral + b.right, lateral + b.bottom);
            return insets;
        });
    }

    private void pedirPermissaoDeNotificacao() {
        if (Build.VERSION.SDK_INT >= 33
                && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            pedidoNotificacao.launch(Manifest.permission.POST_NOTIFICATIONS);
        }
    }

    private void montarLista() {
        for (int i = 0; i < aulas.size(); i++) {
            Aula aula = aulas.get(i);
            RadioButton item = (RadioButton) getLayoutInflater().inflate(R.layout.item_aula, grupoAulas, false);
            item.setId(View.generateViewId());
            item.setTag(i);
            item.setText(montarTexto(aula));
            grupoAulas.addView(item);
            if (i == 0) {
                grupoAulas.check(item.getId());
            }
        }
    }

    private CharSequence montarTexto(Aula aula) {
        SpannableStringBuilder texto = new SpannableStringBuilder(aula.getTitulo());
        texto.setSpan(new StyleSpan(Typeface.BOLD), 0, texto.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        texto.append("\n");
        int inicio = texto.length();
        texto.append(formatar(duracaoDe(aula.getRecurso())));
        texto.setSpan(new ForegroundColorSpan(Color.GRAY), inicio, texto.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        texto.setSpan(new RelativeSizeSpan(0.85f), inicio, texto.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return texto;
    }

    private int duracaoDe(int recurso) {
        MediaMetadataRetriever retriever = new MediaMetadataRetriever();
        try {
            retriever.setDataSource(this, Uri.parse("android.resource://" + getPackageName() + "/" + recurso));
            String valor = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
            return valor == null ? 0 : Integer.parseInt(valor);
        } catch (Exception e) {
            return 0;
        } finally {
            try {
                retriever.release();
            } catch (Exception ignorada) {
            }
        }
    }

    private void reproduzir() {
        if (servico != null && servico.estaTocando()) {
            return;
        }

        int idSelecionado = grupoAulas.getCheckedRadioButtonId();
        if (idSelecionado == -1) {
            Toast.makeText(this, "Selecione uma aula", Toast.LENGTH_SHORT).show();
            return;
        }

        int indice = (int) findViewById(idSelecionado).getTag();
        Aula aula = aulas.get(indice);

        Intent intent = new Intent(this, AudioService.class);
        intent.setAction(AudioService.ACAO_REPRODUZIR);
        intent.putExtra(AudioService.EXTRA_TITULO, aula.getTitulo());
        intent.putExtra(AudioService.EXTRA_RECURSO, aula.getRecurso());
        ContextCompat.startForegroundService(this, intent);

        handler.removeCallbacks(atualizador);
        handler.postDelayed(atualizador, 200);
    }

    private void encerrar() {
        Intent intent = new Intent(this, AudioService.class);
        intent.setAction(AudioService.ACAO_ENCERRAR);
        startService(intent);

        handler.removeCallbacks(atualizador);
        handler.postDelayed(atualizador, 200);
    }

    private void atualizarTela() {
        if (servico != null && servico.estaTocando()) {
            int posicao = servico.getPosicao();
            int duracao = servico.getDuracao();

            painelSelecao.setVisibility(View.GONE);
            painelReproducao.setVisibility(View.VISIBLE);
            tituloAtual.setText(servico.getTitulo());
            barra.setMax(duracao);
            barra.setProgress(posicao);
            tempo.setText(formatar(posicao) + " de " + formatar(duracao));
        } else {
            painelReproducao.setVisibility(View.GONE);
            painelSelecao.setVisibility(View.VISIBLE);
        }
    }

    private String formatar(int milissegundos) {
        int segundos = milissegundos / 1000;
        return String.format(Locale.getDefault(), "%02d:%02d", segundos / 60, segundos % 60);
    }

    @Override
    protected void onStart() {
        super.onStart();
        vinculado = bindService(new Intent(this, AudioService.class), conexao, Context.BIND_AUTO_CREATE);
    }

    @Override
    protected void onStop() {
        super.onStop();
        handler.removeCallbacks(atualizador);
        if (vinculado) {
            unbindService(conexao);
            vinculado = false;
        }
        servico = null;
    }
}