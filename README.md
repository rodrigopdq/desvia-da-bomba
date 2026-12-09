# 💣 Desvia da Bomba

Jogo Android desenvolvido em **Java + layouts XML** (Android Studio) para o Trabalho Final de Desenvolvimento Android, com integração a um WebService REST (JSON) para registrar e consultar partidas.

**Alunos:** Filipe Costa Junqueira, Rodrigo Pinheiro de Queiroz 
— Análise e Desenvolvimento de Sistemas, PUC Goiás

---

## 🎮 Regras do jogo

Um tabuleiro 4x4 mostra **diamantes (💎)** e **bombas (💣)** em casas aleatórias. Cada item fica visível por pouco tempo e depois some.

| Ação | Efeito |
|---|---|
| Tocar num 💎 | **+10 pontos** |
| 5 ou mais 💎 seguidos (combo) | **+5 de bônus** em cada acerto |
| Tocar numa 💣 | **−15 pontos** e perde **1 vida** ❤️ |
| Tocar numa casa vazia | **−2 pontos** (e quebra o combo) |
| Deixar um 💎 sumir | quebra o combo |

**Fim da partida:** quando o tempo de **30 segundos** acaba ou quando o jogador perde as **3 vidas**.

**Dificuldade progressiva:** quanto maior a pontuação, mais rápido os itens aparecem e somem, maior a chance de bomba e, a partir de 150 pontos, podem surgir dois itens de uma vez.

---

## ✅ Funcionalidades (requisitos do trabalho)

| Requisito | Onde está |
|---|---|
| Tela inicial com nome, identidade visual, botões e recorde | `MainActivity` / `activity_main.xml` |
| Mecânica com pontuação em tempo real, tempo limite e feedback visual | `GameActivity` (placar, barra de tempo, cores, animações, textos "+10", "BOOM!") |
| Jogar novamente após o término | `AlertDialog` de fim de jogo → "Jogar novamente" |
| **SharedPreferences** para o recorde | `RecordeManager` (salva recorde e último apelido) |
| **AlertDialog** de fim de partida | `GameActivity.mostrarDialogoFim()` → "Jogar novamente" / "Tela inicial" |
| AlertDialog de desistência (opcional) | `GameActivity.mostrarDialogoPausa()` (botão Desistir ou voltar do celular) |
| **POST** no WebService ao fim da partida | `WebServiceClient.registrarJogada()` |
| **GET** no WebService | `WebServiceClient.listarJogadas()` |
| Histórico com **RecyclerView** (10 recentes + top 10) | `HistoricoActivity` + `JogadaAdapter` |
| Destaque das 3 maiores pontuações | `JogadaAdapter` (🥇 ouro, 🥈 prata, 🥉 bronze) |
| Aviso de lista vazia / falha na consulta | `HistoricoActivity.mostrarMensagem()` + botão "Tentar novamente" |
| Funciona sem conexão | Falha no POST só mostra um aviso; o recorde local continua salvo |

**Extras (AED):** efeitos sonoros (`SomEfeitos`, com `ToneGenerator`), animações (logo pulsando, itens surgindo, célula tremendo, feedback animado), vibração ao tocar na bomba, dificuldade progressiva e sistema de combo.

---

## 🌐 Integração com o WebService

**Endpoint:** `https://ferdinandizdoom.com/trabalho_final/api/jogadas.php`

Todos os registros deste jogo usam o campo `grupo = "desvia_bomba_rodrigopdq"`, para separá-los das partidas dos outros alunos no banco compartilhado. O valor fica em `WebServiceClient.GRUPO`.

### POST — registrar partida
Enviado automaticamente ao fim de cada partida (`Content-Type: application/json`):

```json
{
  "jogador": "Rodrigo",
  "grupo": "desvia_bomba_rodrigopdq",
  "data": "2026-12-09",
  "pontuacao": 180,
  "duracao": 30,
  "novo_recorde": true
}
```

| Campo | Requisito atendido |
|---|---|
| `jogador` | identificação/apelido do jogador |
| `data` | data da partida |
| `pontuacao` | pontuação obtida |
| `duracao` | duração da partida em segundos |
| `novo_recorde` | indicação de novo recorde |

> Observação: a API do professor não documenta o campo `novo_recorde`. O app envia o campo mesmo assim (ele aparece no JSON e no log), mas o servidor pode não armazená-lo.

### GET — consultar partidas
```
GET https://ferdinandizdoom.com/trabalho_final/api/jogadas.php?grupo=desvia_bomba_rodrigopdq&limite=200
```
Resposta:
```json
{
  "sucesso": true,
  "jogadas": [
    {"id": 42, "jogador": "Rodrigo", "grupo": "desvia_bomba_rodrigopdq",
     "data": "2026-12-09", "pontuacao": 180, "duracao": 30}
  ]
}
```
Com a resposta, o app monta duas listas:
- **10 Recentes:** ordenadas por `id` (mais recente primeiro), as 10 primeiras;
- **Top 10:** ordenadas por `pontuacao` (maior primeiro), as 10 primeiras. A API não ordena por pontuação, por isso a ordenação é feita no app.

### Como as chamadas são feitas
- `HttpURLConnection` (nativo do Android), sem bibliotecas externas;
- as chamadas rodam numa thread separada (`ExecutorService`) e o resultado volta para a tela por um `Handler` na thread principal;
- JSON montado e lido com `org.json` (`JSONObject` / `JSONArray`).

### Como ver as chamadas HTTP e o JSON
1. **Logcat** no Android Studio: filtre pela tag **`WS_HTTP`**. Aparecem método, URL, JSON enviado, código HTTP e JSON recebido:
   ```
   D/WS_HTTP: --> POST https://ferdinandizdoom.com/trabalho_final/api/jogadas.php
   D/WS_HTTP: --> JSON enviado: {"jogador":"Rodrigo",...}
   D/WS_HTTP: <-- HTTP 200 (POST)
   D/WS_HTTP: <-- JSON recebido: {...}
   ```
2. **No próprio app:** na tela *Histórico de Jogadas*, o botão **"Ver JSON"** mostra as últimas chamadas HTTP com os dados enviados e recebidos.

---

## 🗂️ Estrutura do projeto

```
app/src/main/
├── AndroidManifest.xml            (permissão INTERNET, 3 activities)
├── java/com/rodrigopdq/desviabomba/
│   ├── MainActivity.java          tela inicial
│   ├── GameActivity.java          mecânica do jogo, timer, AlertDialogs, POST
│   ├── HistoricoActivity.java     histórico (GET + RecyclerView)
│   ├── JogadaAdapter.java         adapter do RecyclerView + destaque top 3
│   ├── Jogada.java                modelo + conversão JSON
│   ├── WebServiceClient.java      chamadas HTTP (GET/POST) + log
│   ├── RecordeManager.java        SharedPreferences
│   └── SomEfeitos.java            efeitos sonoros
└── res/
    ├── layout/   activity_main, activity_game, activity_historico, item_jogada
    ├── values/   strings, colors, themes
    ├── drawable/ ic_bomba (logo vetorial), fundos
    └── anim/     pulsar (animação do logo)
```

---

## ▶️ Como executar

1. Abra a pasta do projeto no **Android Studio** (File → Open).
2. Aguarde o *Gradle Sync* (se o Android Studio sugerir atualizar o Android Gradle Plugin, pode aceitar).
3. Rode num emulador ou celular com **Android 7.0 (API 24) ou superior** e com internet.

Requisitos: JDK 17 (o embutido no Android Studio serve), compileSdk 34.
