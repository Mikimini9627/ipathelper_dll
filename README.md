# IpatHelper

**IpatHelper.dll** は [JRA](https://www.jra.go.jp/) の即PAT（I-PAT）投票機能を各種プログラムから呼び出すためのWindows用DLLモジュールです。  
中央競馬・地方競馬・海外競馬・WIN5 に対応しており、ログイン・入出金・馬券購入・購入履歴取得・オッズ取得・出馬表取得・開催場一覧取得・お知らせ取得までの一連のフローを、シンプルな公開APIで操作できます。

> 個人でJV-Link関連の実装をしていたところ「投票モジュールを自分用に作っておきたいな」と思ったのが開発のきっかけです。  
> 最終的にはプログラミングを通して競馬に興味をもってもらうことを目的として公開しました。

---

## 📦 バイナリのダウンロード

ビルド済みバイナリは [リリースページ](https://github.com/Mikimini9627/ipathelper_dll/releases/latest) からダウンロードできます。  
実行環境に合わせて **x64 / x86** の zip を選択してください（`IpatHelper.dll` と `IpatHelper.lib` を同梱しています）。

最新のビルド成果物は [`builds/`](https://github.com/Mikimini9627/ipathelper_dll/tree/master/builds) からも直接参照できます。

公開APIの詳細については [関数仕様書](/builds/関数仕様書.md) を参照してください。

---

## ✨ 機能一覧

### ログイン / ログアウト
- 中央競馬・地方競馬の両方へまとめてログイン
- `Login` / `Logout` で一括管理
- 投票受付時間外やメンテナンス中は `FAILED_OUT_OF_SERVICE` が併せて立ちます。この場合は即座に再試行しても必ず失敗するため、時間をおいて再試行してください
- 片方の会場だけログインできた場合は、同じ認証情報でもう一度 `Login` を呼ぶと、**ログインできていない会場だけ**にログインします

### 入出金
- 登録口座からの入金 (`Deposit`) および全額出金 (`Withdraw`)
- 指示の完了後、**残高への反映を確認できた場合のみ成功**を返します（反映待ちのタイムアウトは `SetAutoDepositFlag` の `usConfirmTimeout`、デフォルト: 10,000ms）
- リトライ回数 (`usRetryCount`、デフォルト: 10回) が適用されるのは**実行前の準備段階のみ**です。入出金の実行そのものは、結果を受信できなくても I-PAT 側で成立している可能性があるため再送しません（二重入出金の防止）
- 実行を指示した後に結果を確認できなかった場合は `RESULT_UNKNOWN` が立ちます。**残高を確認するまで再実行しないでください**
- **PayPay（コード決済アプリ）を登録口座にしている会員は利用できません**。通信を行わず `UNSUCCESS` を返します。PayPay **銀行** は利用できます（別物です）
- **自動入金フラグ** (`SetAutoDepositFlag`) を設定しておくと、馬券購入時に残高不足が検出された場合、あらかじめ指定した金額を自動入金してから購入に進みます

### 馬券購入状況の取得
- `GetPurchaseData` で残高・当日/累計の購入額・払戻額・購入済み馬券一覧を取得
- 内容を解析できなかった明細は `ucDecisionFlag` が `DECISION_FLAG_PARSE_FAILED`（0）になり、**他の明細は正常に返されます**（1件も解析できなかった場合のみ関数自体が失敗します）
- 一部の受付だけ明細を取得できなかった場合は、`SUCCESS` と同時に `FAILED_COMMUNICATE_CHUOU` / `FAILED_COMMUNICATE_CHIHOU` が立ちます。履歴の欠けを検出したい場合はこれらのフラグも確認してください
- `GetPurchaseSummary` は残高と購入額・払戻額だけを取得します。馬券の明細を取得しないため短時間で終わります
- `ucReceiptNo` では 256 以上の受付番号を表せません（0 になります）。正確な番号は `GetReceiptNumbers` で取得してください
- 同じ構造体を使い回す場合、次の取得前に必ず `ReleasePurchaseData` を呼んでください（未解放のまま再取得するとリークします）

### 馬券購入
- `GetBetInstance` で購入情報を構築し、`Bet` で一括購入
- WIN5専用の `GetBetInstanceWin5` / `BetWin5` にも対応
- WIN5の**セレクト / ランダム購入**は `BetWin5Auto`（**中央競馬のみ**。点数 1〜50、軸馬は5レース分をカンマ区切りで指定し、`0` にしたレースは I-PAT が選びます。`0` にできるのは 1〜4 レースです）。**買い目は I-PAT が生成してそのまま購入されるため、内容を事前に確認することはできません**
- 指定できる開催日は**日本時間の前日〜6日後**だけです。それ以外は `UNSUCCESS` で失敗します
- WIN5 の買い目は**5レース分ちょうど**を指定してください
- 途中で失敗しても、それまでに購入した分は取り消されません（`PARTIALLY_PURCHASED`）。確定を送信した後に結果を確認できない場合は `RESULT_UNKNOWN` が立ちます。どちらも**同じ買い目をそのまま渡し直すと二重購入になるおそれがあります**（「[失敗したときに再実行してよいか](#失敗したときに再実行してよいか)」参照）
- 購入方式: **通常 / フォーメーション / ボックス / ながし（1着・2着・3着・軸2頭）/ マルチ**
- 式別: **単勝 / 複勝 / 枠連 / 馬連 / ワイド / 馬単 / 三連複 / 三連単 / 応援馬券（単勝＋複勝）**
- 金額は **100円単位**。**1回の送信あたりの合計購入金額は 1,000,000 円が上限**です
- 買い目の馬番は **1〜18（海外は 1〜24）**、枠番は 1〜8。範囲外の馬番や、方式・式別と列数が合わない買い目は黙って無視せず `UNSUCCESS` で失敗します
- `Bet` / `BetWin5` の `usWaitMilliseconds`（デフォルト: 500ms）は**分割送信の間隔**であり、タイムアウトではありません。購入に失敗する場合は値を大きくして調整してください
- ながし・マルチは中央・地方・海外すべてで指定可能

### オッズ取得
- `GetOdds` で指定レース・式別のオッズを取得（**中央競馬・地方競馬・海外競馬に対応**）
- 単勝・複勝は基本オッズ、枠連〜三連単は全通りのオッズ表を取得
- オッズは **10倍の整数**で格納されます（例: 12.3倍 → `123`）。複勝・ワイドは下限を `unOdds`、上限を `unOddsHigh` に格納します
- 海外開催は**中央競馬へのログインが必要**で、**枠連を指定すると `UNSUCCESS`** になります
- 応援馬券はオッズの式別ではないため指定できません。単勝・複勝を個別に取得してください
- 取得後は必ず `ReleaseOddsData` でメモリを解放してください

### 出馬表取得
- `GetRaceCard` で指定レースの出馬表（出走馬一覧）を取得（**中央競馬・地方競馬・海外競馬に対応**）
- 枠番・馬番・馬名・性齢・馬体重・騎手・斤量・調教師・単勝人気・単勝/複勝オッズを取得
- あわせて**レース名**（`szRaceName`）・**発売締切時刻**（`szDeadline`）・**発売状態**（`ucRaceStatus`: 発売中 / 発売終了 / 発売中止 / 発売前）を取得（**海外開催でも取得可能**）
- 海外開催は**中央競馬へのログインが必要**で、取得できる項目が国内より少なく、**馬番・馬名・単勝人気・単勝/複勝オッズと、レース名・発売締切時刻・発売状態のみ**です（枠番・性齢・馬体重・騎手・斤量・調教師は 0 または空文字になります）
- 文字列は UTF-8。取得後は必ず `ReleaseRaceCardData` でメモリを解放してください

### 開催場一覧取得
- `GetKaisaiList` で本日開催されている開催場の一覧を取得（**中央競馬・地方競馬・海外競馬に対応**）
- 開催場ごとに、レース番号・発売締切時刻・発売状態・レース名も併せて返します。開催中の開催場を調べるために `GetRaceCard` を開催場の数だけ呼ぶ必要はありません
- ログイン済みの会場が対象です（海外は中央競馬へのログインが必要）。一部だけ取得に失敗した場合は、取得できた分を返したうえで `SUCCESS` と同時に `FAILED_CHUOU` / `FAILED_CHIHOU` が立ちます
- 文字列は UTF-8。取得後は必ず `ReleaseKaisaiData` でメモリを解放してください

### お知らせ取得
- `GetNotice` で現在有効なお知らせを取得（中央・地方のどちらか一方へのログインが必要）
- 重要なお知らせの本文に加え、お知らせ一覧（タイトル・日付・URL 等）を全件取得
- お知らせが無い場合は本文が空文字・件数 0 で**成功**を返します
- 文字列は UTF-8。取得後は必ず `ReleaseNoticeData` でメモリを解放してください

---

## 🌏 対応競馬場

### 中央競馬 (JRA)
札幌、函館、福島、新潟、東京、中山、中京、京都、阪神、小倉

### 地方競馬 (NAR)
園田、姫路、名古屋、門別、盛岡、水沢、浦和、船橋、大井、川崎、笠松、金沢、高知、佐賀

### 海外
ロンシャン、シャティン、サンタアニタ、ドーヴィル、チャーチルダウンズ、キングアブドゥルアジーズ、アスコット、ベルモントパーク

---

## 🔧 公開API

```c
// ログイン
unsigned int Login(const char szINetId[], const char szId[], const char szPassword[], const char szPars[]);

// ログアウト
unsigned int Logout();

// 入金(PayPay(コード決済アプリ)を登録口座にしている場合は非対応。PayPay銀行は可)
unsigned int Deposit(const unsigned int unDepositValue, const unsigned short usRetryCount = 10);

// 全額出金(同上)
unsigned int Withdraw(const unsigned short usRetryCount = 10);

// 馬券購入状況の取得
unsigned int GetPurchaseData(ST_PURCHASE_DATA* pobjStatus);
void         ReleasePurchaseData(ST_PURCHASE_DATA* pobjStatus);

// 残高・購入額だけを取得(馬券の明細を取得しないため短時間で終わる)
unsigned int GetPurchaseSummary(ST_PURCHASE_DATA* pobjStatus);

// 直前のGetPurchaseDataの受付番号を取得(通信なし。256以上の番号も取得できる)
unsigned int GetReceiptNumbers(unsigned int* punReceiptNo, const unsigned int unCapacity,
                               unsigned int* punCount);

// 直前のAPIの詳しい結果を取得(通信なし。エラーコード・購入済みの件数と金額)
unsigned int GetLastResult(ST_LAST_RESULT* pobjResult);

// 馬券購入
unsigned int GetBetInstance(const unsigned short usPlace, const unsigned char ucRaceNo,
                             const unsigned short usYear, const unsigned char ucMonth,
                             const unsigned char ucDay, const unsigned char ucHoushiki,
                             const unsigned char ucShikibetsu, const unsigned int nKingaku,
                             const char szKaime[], ST_BET_DATA* pobjBetData);
// usWaitMilliseconds は分割送信の「間隔」(ms)。タイムアウトではない
unsigned int Bet(const ST_BET_DATA pobjBetData[], const unsigned short usBetCount,
                 const unsigned short usWaitMilliseconds = 500);

// WIN5購入
unsigned int GetBetInstanceWin5(const unsigned int unKingaku, const unsigned short usYear,
                                  const unsigned char ucMonth, const unsigned char ucDay,
                                  const char szKaime[], ST_BET_DATA_WIN5* pobjBetData);
unsigned int BetWin5(const ST_BET_DATA_WIN5 objBetData, const unsigned short usWaitMilliseconds = 500);

// WIN5をセレクト/ランダムで購入する(中央競馬のみ。買い目はI-PATが生成し、そのまま購入される)
unsigned int BetWin5Auto(const unsigned char ucMode, const char szAxisUmaban[],
                          const unsigned short usBetCount, const unsigned int unKingaku,
                          const unsigned short usYear, const unsigned char ucMonth,
                          const unsigned char ucDay);

// 自動入金フラグの設定
unsigned int SetAutoDepositFlag(const bool bEnable, const unsigned int unDepositValue = 1000,
                                 const unsigned short usConfirmTimeout = 10000);

// オッズ取得(中央競馬・地方競馬・海外競馬に対応。海外は枠連不可)
unsigned int GetOdds(const unsigned short usPlace, const unsigned char ucRaceNo,
                     const unsigned char ucShikibetsu, ST_ODDS_DATA* pobjOdds);
void         ReleaseOddsData(ST_ODDS_DATA* pobjOdds);

// 出馬表取得(中央競馬・地方競馬・海外競馬に対応)
unsigned int GetRaceCard(const unsigned short usPlace, const unsigned char ucRaceNo,
                         ST_RACECARD_DATA* pobjRaceCard);
void         ReleaseRaceCardData(ST_RACECARD_DATA* pobjRaceCard);

// 本日の開催場一覧を取得(中央競馬・地方競馬・海外競馬に対応)
unsigned int GetKaisaiList(ST_KAISAI_DATA* pobjKaisai);
void         ReleaseKaisaiData(ST_KAISAI_DATA* pobjKaisai);

// お知らせ取得(中央・地方のどちらか一方へのログインが必要)
unsigned int GetNotice(ST_NOTICE_DATA* pobjNotice);
void         ReleaseNoticeData(ST_NOTICE_DATA* pobjNotice);

// ログコールバックの登録(nullptrで解除)
void         SetLogCallback(LogCallback callback, int nMinLevel);
```

戻り値は `RETURN_VALUE` 列挙体のビットフラグです。

| 値 | 意味 |
|---|---|
| `SUCCESS` | 処理成功 |
| `UNSUCCESS` | 処理失敗 |
| `FAILED_CHUOU` | 中央競馬での処理失敗 |
| `FAILED_CHIHOU` | 地方競馬での処理失敗 |
| `FAILED_COMMUNICATE_CHUOU` | 中央競馬との通信失敗 |
| `FAILED_COMMUNICATE_CHIHOU` | 地方競馬との通信失敗 |
| `FAILED_OUT_OF_SERVICE` | サービス時間外（`FAILED_CHUOU` / `FAILED_CHIHOU` と併せて立ちます） |
| `RESULT_UNKNOWN` | 結果不明。購入・入出金が**成立している可能性があります**（失敗フラグと併せて立ちます） |
| `PARTIALLY_PURCHASED` | 失敗したが、一部の馬券は購入済み（失敗フラグと併せて立ちます） |

判定はビット演算で行ってください。

```cpp
unsigned int ret = Bet(betData, 1);

if (ret & (unsigned int)RETURN_VALUE::SUCCESS) {
    // 購入成功
}
if (ret & (unsigned int)RETURN_VALUE::FAILED_OUT_OF_SERVICE) {
    // 投票受付時間外またはメンテナンス中。時間をおいて再試行する
}
```

> `FAILED_OUT_OF_SERVICE` は投票受付時間外が最も多い原因で、メンテナンス中とは区別できません。
> 発売時間は季節や開催により変動します。

### 失敗したときに再実行してよいか

購入と入出金では、`RESULT_UNKNOWN` と `PARTIALLY_PURCHASED` を確認するまで再実行しないでください。

```cpp
if (!(ret & (unsigned int)RETURN_VALUE::SUCCESS)) {
    if (ret & (unsigned int)RETURN_VALUE::RESULT_UNKNOWN) {
        // 成立している可能性がある。GetPurchaseData で履歴と残高を確かめるまで再実行しない
    }
    if (ret & (unsigned int)RETURN_VALUE::PARTIALLY_PURCHASED) {
        // 一部は購入済み。どこまで購入したかを確かめ、残りだけを購入し直す
        ST_LAST_RESULT result = {};
        GetLastResult(&result);
        printf("購入済み: 中央 %u 件 / 地方 %u 件 / 海外 %u 件\n",
               result.objChuou.unBetCount, result.objChihou.unBetCount,
               result.objInternational.unBetCount);
    }
}
```

### 🧵 呼び出し規約とスレッド安全性

- 公開関数・コールバックはすべて **`__cdecl`** です。x86 版を使う場合は呼び出し側で明示してください
  （C#: `[DllImport("IpatHelper.dll", CallingConvention = CallingConvention.Cdecl)]` /
  Python: `ctypes.WinDLL` ではなく **`ctypes.CDLL`**）。
- 全関数を複数スレッドから呼び出せます。ただし通信を伴う関数は同時に 1 つしか実行されないため、
  先行する呼び出しが完了するまで待ちます（投票・入出金は残高反映待ちを含むため数分に及ぶことがあります）。
- `GetBetInstance` / `GetBetInstanceWin5` は通信を行わないため、他の関数の実行中でも並行して呼び出せます。
- 例外は送出しません。失敗はすべて戻り値のフラグで返ります。
- `SetAutoDepositFlag` の `bEnable` は C++ の `bool`（1バイト）です。C# では `[MarshalAs(UnmanagedType.I1)]` を指定してください。

### 🪵 ログの取得

入出金ではエラーコードを取得できないため、戻り値だけでは失敗の理由が分かりません。
**入出金の失敗の原因を知るには `SetLogCallback` が唯一の手段です。**（購入やオッズ取得などの失敗は、`GetLastResult` で I-PAT のエラーコードとメッセージを確認できます）

```cpp
void __cdecl OnLog(int nLevel, const char* pszMessage)
{
    static const char* aszLevel[] = { "TRACE", "INFO", "WARN", "ERROR" };
    printf("[%s] %s\n", aszLevel[nLevel], pszMessage);  // pszMessage は UTF-8
}

SetLogCallback(OnLog, LOG_LEVEL_INFO);   // 調査時は LOG_LEVEL_TRACE
```

- 失敗した段階・画面 ID・画面タイトルは `LOG_LEVEL_ERROR` で通知されます。
- **I-PAT が表示した拒否理由を含む画面の抜粋は `LOG_LEVEL_TRACE` のときのみ**通知されます
  （口座番号や残高を含み得るため、調査時のみ指定してください）。
- **コールバック内から本 DLL の API を呼び返さないでください**（デッドロックします）。
- 呼び出し規約は `__cdecl` です（C#: `[UnmanagedFunctionPointer(CallingConvention.Cdecl)]` /
  Python: `CFUNCTYPE` と `ctypes.CDLL`）。

詳細は [`builds/関数仕様書.md`](builds/関数仕様書.md) の「SetLogCallback」を参照してください。

### ♻️ DLL のアンロード手順

`FreeLibrary`（C# の `NativeLibrary.Free` / `AssemblyLoadContext` のアンロード、Java の JNI アンロード、
Python の DLL 解放を含む）で **DLL を明示的にアンロードする場合は、次の順序を守ってください。**

1. すべての API 呼び出しが戻っていることを確認する（他スレッドで実行中の呼び出しが 1 つも無い状態にする）
2. `Logout()` を呼ぶ
3. `SetLogCallback(nullptr, ...)` でコールバックを解除する
4. `FreeLibrary` する

- 実行中の呼び出しが残ったままアンロードした場合の動作は**未定義**です。
- `SetLogCallback` は戻った時点で実行中のコールバックが存在しないことを保証します。解除せずにアンロードすると、
  解放済みのコードへコールバックする可能性があります（C# のデリゲートが GC された場合も同様です）。
- `Logout` を省略すると、I-PAT 側ではログアウトされないまま残ります。

> **プロセス終了時にこの手順は不要です。** OS がプロセスごと解放します。

---

## 🚀 クイックスタート

実装サンプルをリポジトリ内に用意しています（`sample_app/` 配下に C++ / C# / Java / Python）。各言語ごとのサンプルを参考にしてください。  
主要言語向けにはラッパーライブラリを配布しているため、DLL を直接扱わずに導入できます。

**Python（PyPI）** — [ipathelper](https://pypi.org/project/ipathelper/)

```bash
pip install ipathelper
```

**C# / .NET（NuGet）** — [IpatHelperNet](https://www.nuget.org/packages/IpatHelperNet)

```bash
dotnet add package IpatHelperNet
```

どちらのパッケージにも DLL（x64 / x86）が同梱されるため、DLL の個別配置は不要です。
取得したデータのメモリ解放もライブラリが行うため、`Release*` を呼ぶ必要はありません。

---

## 💻 動作環境

| 項目 | 内容 |
|---|---|
| 対応OS | Windows 10 以降（64bit / 32bit） |
| 動作確認OS | Windows 11 64bit |
| 追加のインストール | 不要 |

---

## ⚠️ 注意事項

- `IpatHelper.dll` 本体のソースコードは非公開です
- 本モジュールおよびサンプルアプリの利用によって生じた損害について、作者は一切の責任を負いません
- スマートUMACAへの対応は今後追加予定です
