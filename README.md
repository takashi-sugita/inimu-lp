# inimu Landing Page（卒業制作）

## バックエンド開発

既存の架空LPに体験情報表示、予約入力・確認・登録と管理者向け予約管理を追加した学習用デモです。予約は学習用MySQLに保存されます。実店舗の予約、決済、メール・SMS送信は行いません。個人情報を入力せず、サンプル情報をご利用ください。

### 構成と機能

ブラウザ → Spring Security → Spring Boot REST API → Service → MyBatis → MySQL。Java 21、Spring Boot 3.5.16、MyBatis Spring Boot Starter 3.0.5、MySQL 8.0.44、Maven 3.9.11（Dockerビルド時）を使用します。確認したDocker Composeはv5.5.1です。

- F-001〜008：体験情報、予約入力、サンプル生成、検証、確認・修正、登録・完了。
- F-009〜016：管理者ログイン・ログアウト、一覧・詳細・更新・削除、ID・希望日検索、登録日時・希望日時ソート。
- F-019：既存LPのFAQ、メニュー、演出、架空サイトの注意表示。
- F-017（ページネーション）・F-018（CSV出力）は今回の対象外です。

サンプルはJST翌日〜30日後、10:30〜17:00の30分刻み、1〜10名、架空名、`demo-`＋8桁の16進数＋`@example.com`を生成します。通常入力は生成範囲に制限されません。生成ボタンだけでは通信・DB登録を行いません。確認情報はサーバーセッションに保存し、確定時にDB登録します。

ルートのHTML・CSS・JS・画像を原本として、Mavenビルド時にSpring Bootへコピーします。管理画面のHTMLは `src/main/resources/admin/` に置き、認可されたURLから配信します。GitHub PagesにはJava・DBがないためAPIと管理者ログインは動作せず、体験情報を取得できない場合は予約ボタンが無効になります。Pages上の管理者ログインリンクも利用できません。

### フォルダの見方（提出・テスト）

- **アプリ本体**：ルートの HTML、`css/`、`js/`、`assets/`、`src/main/`、`db/`、`pom.xml`、`Dockerfile`、`compose.yaml`。ビルドや起動に使います。
- **テスト用**：`tests/`、`src/test/`、ルートの `compose.test.yaml`、`compose.init-test.yaml`、`compose.performance.yaml`、`compose.audit-*.yaml`。Compose ファイルはテスト環境の設定です。
- **設計資料** docs/  
  仕様書：inimu_db_design_v1_0.docx  
  DB設計書：inimu_functional_spec_v1_2.docx  
  テスト報告書：inimu_test_report_v1_0.xlsx
- **テストの証跡**：`docs/test-evidence/2026-12-03/` に追加確認の結果をまとめています。
- **自動生成・ローカル用**：`target/` は Maven の生成物、`debug.log` はログ、`.env` は各自の秘密情報を含む設定です。いずれも Git の対象外です。`.env.example` は設定例です。

ルートのテスト用 Compose ファイルは、既存のテスト手順や相対パスとの互換性のため、そのまま置いています。Docker のデータは通常このフォルダ内ではなく Docker ボリュームに保存されます。停止・削除は対象のデータを確認してから行ってください。

### 主なディレクトリ

- `src/main/java/`：API、認証、サービス、DBアクセス。
- `src/main/resources/`：アプリ設定、SQLマッピング、管理画面。
- `db/`：初回起動時のスキーマと初期データ。
- `tests/`、`src/test/`：JavaScript・HTTP・Javaなどのテスト。
- `docs/`：設計資料、API仕様、最終確認、テスト報告。
- ルートのHTML、`css/`、`js/`、画像：既存LPと予約画面の原本。

### 環境変数

Docker Desktopを起動し、まだ `.env` がない場合のみ次を実行して、各値をローカル用の値に変更します。既存の `.env` は上書きしません。`.env` はGit管理外です。

VS Codeからの起動では `.env` をJavaのプロパティ形式としても読み込みます。各値は `.env.example` のように引用符で囲まず `KEY=value` とし、パスワードには英数字・ハイフン・アンダースコアなどを使用してください。OS環境変数を明示した場合はそちらが優先されます。

```powershell
if (-not (Test-Path .env)) { Copy-Item .env.example .env }
```

| 変数 | 用途 |
|---|---|
| MYSQL_DATABASE | DB名。初期SQLに合わせ `inimu_db` |
| MYSQL_USER / MYSQL_PASSWORD | アプリ用DBユーザーとパスワード。ユーザー名は英数字・アンダースコア |
| MYSQL_ROOT_PASSWORD | MySQL初期設定用のrootパスワード |
| ADMIN_USERNAME / ADMIN_PASSWORD | 管理者が0件の場合に登録する初期IDとパスワード |

管理者が1件でも存在すれば無効なアカウントを含め追加・上書きしません。IDは1〜64文字で大小文字を区別し、パスワードは1〜72 UTF-8バイトです。DBのユーザー名・パスワードは初回初期化時に作成されるため、その後に `.env` だけを変更してもDB内の資格情報は変わりません。

### 起動方式A：Docker Compose

```powershell
docker compose up -d --build
docker compose ps
docker compose logs -f app
```

ログ表示の終了は Ctrl+C です。一般画面は `http://localhost:8080/`、管理画面は `http://localhost:8080/admin/login` です。管理者IDとパスワードは上記環境変数の値を使用します。公開ポートはlocalhostに限定します。

```powershell
docker compose stop
```

停止時も開発DBのDockerボリュームは保持されます。DBの初期SQLは**新規ボリュームの初回起動時のみ** `db/schema.sql` → `db/data.sql` の順で実行され、既存DBでは再実行されません。初期化やボリューム削除は保存データを失うため、必要性と対象を確認してから実施してください。

### 起動方式B：VS CodeのRUNボタン

Java 21とVS CodeのJava拡張を用意します。Dockerのアプリが起動中なら、8080番の競合を避けるためアプリだけ停止し、DBを起動します。

```powershell
docker compose stop app
docker compose up -d db
docker compose ps
```

DBがhealthyになったら、プロジェクトフォルダーを開いたVS Codeで `src/main/java/com/inimu/InimuApplication.java` のRUNを使います。プロジェクト直下の `.env` をJavaが読み込み、DBユーザー名とパスワードは `MYSQL_USER`・`MYSQL_PASSWORD` を使用します。VS Codeを閉じたり、外部PowerShellで環境変数を設定したりする必要はありません。利用者がRUN起動から予約登録・管理画面での確認まで実ブラウザで確認済みです。終了時はVS Codeの停止操作でJavaを止め、必要に応じて `docker compose stop db` でDBを停止します。DBボリュームは保持されます。

### APIとテスト

API一覧、リクエスト・レスポンス、CSRF・認証、検証条件は [docs/api-specification.md](docs/api-specification.md)、実施結果・制約は [docs/test-report.md](docs/test-report.md)、設計との照合は [docs/final-review.md](docs/final-review.md) を参照してください。

```powershell
# Java / MockMvc / MySQL。開発DBとは別の一時MySQLを使用。
docker compose -f compose.test.yaml run tests

# JavaScript（Node.js 18以降）
node --test tests/sample-generator.test.cjs tests/reserve-ui.test.cjs tests/booking-flow.test.cjs tests/plan-ui.test.cjs tests/admin-ui.test.cjs
```

HTTP結合テストの前に `powershell -NoProfile -File tests/test-image-freshness.ps1` で共通イメージの存在・鮮度を確認します。存在しない、鮮度が不明、またはソース・ビルド条件に変更がある場合は `powershell -NoProfile -File tests/test-image-freshness.ps1 -Build` でビルドします。外部ベースイメージ・依存先の更新は鮮度確認の対象外です。次に `docker compose -f compose.test.yaml up -d --no-build browser-app` で専用アプリを起動し、`powershell -NoProfile -ExecutionPolicy Bypass -File tests/step10-api.ps1` と `powershell -NoProfile -ExecutionPolicy Bypass -File tests/step11-api.ps1` を実行します。通常テストのComposeプロジェクトは `inimu-test`、共通イメージは `inimu-test-app:local`、専用アプリはlocalhost:18080です。一時DBは停止すると内容が失われ、開発DBとは別です。リソースの削除前には対象を示し、利用者の承認を得ます。

初期データの再起動テストは専用の名前付きボリュームを使います。初回は対象プロジェクト・ボリュームが未使用であることを確認してください。テストは専用DBだけを再起動し、ボリュームは削除しません。

```powershell
docker compose -f compose.init-test.yaml up -d --wait
powershell -NoProfile -ExecutionPolicy Bypass -File tests/init-restart.ps1
```

F003-10・19は上記の専用アプリ起動後、`powershell -NoProfile -ExecutionPolicy Bypass -File tests/f003-db-check.ps1` を実行します。模擬DOMと実HTTP・専用DBを組み合わせ、Node.js 22のDockerイメージを使用します。

性能測定は専用の一時DBに100件を投入し、localhost:18081を使用します。

```powershell
powershell -NoProfile -File tests/test-image-freshness.ps1
docker compose -f compose.performance.yaml up -d --wait --no-build
powershell -NoProfile -ExecutionPolicy Bypass -File tests/performance.ps1
```

### よくある問題

- 8080が使用中：DockerアプリとVS CodeのJavaを同時に起動していないか確認する。
- DB接続エラー：Docker Desktop、`docker compose ps` のDB状態、プロジェクト直下の `.env` と既存DB側の資格情報を確認する。別途 `DB_USERNAME` や `DB_PASSWORD` がOS環境変数に設定されていると、そちらが優先される。
- 管理者ログイン失敗：初期登録後に環境変数だけを変更してもDBの管理者は変更されない。5回失敗後は同一ID・送信元で15分間制限される。
- GitHub Pagesで体験情報を取得できない：Pagesは静的配信のためバックエンドを起動できない。ローカルのSpring Bootから確認する。

フレグランス専門店「inimu」のワークショップを紹介する架空のLPです。**実在のサービスとは内容が異なり本ページでの予約は受け付けていません。**

## 画面と技術構成

- `index.html`：コンセプト、体験フロー、料金、利用シーン、FAQ、アクセス、予約導線
- `reserve.html`：予約入力デモ
- `confirm.html`：入力内容確認デモ
- `complete.html`：操作完了デモ
- `css/style.css`：基本スタイル・予約画面など
- `css/lp.css`：LP用の追加スタイル
- `js/main.js`：メニュー開閉と予約APIとの連携
- `js/admin.js`：管理画面の認証・予約管理APIとの連携
- `src/main/resources/admin/`：認可された画面URLから配信する管理画面
- `js/sample-generator.js`：JST翌日〜30日後、10:30〜17:00の30分刻み、1〜10名、架空名、demo-8桁の16進数@example.comを生成
- `js/site-notice.js`：架空サイトの確認ダイアログ
- `js/concept-motion.js`、`js/flow-motion.js`、`js/section-motion.js`：画面演出

> 予約確認情報はサーバーセッションに保存され、確定時に学習用DBに登録されます。メール送信・実店舗への予約は行いません。個人情報を入力せず、フォームの「サンプル情報を入力」を利用してください。

## 設計から実装への変更履歴

### 記録方針

ワイヤーフレームとデザインガイドラインは当初の設計記録として保持し、実装後の変更点とその理由を以下に残します。実際の制作では画面を確認しながら改善案を考えたため、初期資料を完成画面に合わせて書き換えるのではなく、変更の経緯を明示します。

| 対象 | 当初の設計 | 実装結果（確認できた内容） | 変更理由・判断 |
|---|---|---|---|
| コンセプト紹介 | 体験の魅力・特徴を紹介する構成 | `index.html` の CONCEPT セクション（`#about`）に3つのコンセプトカードを配置 | 「体験の魅力」と「体験の流れ」の紹介内容の重複を避けるため |
| 体験の流れ | 香りを選ぶ、組み合わせを考える、調合する、完成・持ち帰りの4STEP | `#flow` に受付、香りの選択、調香、お渡しの4ステップに変更 | 来店して最初の動線の明示が必要と考えたため |
| 基本配色 | ガイドラインではプラム系 `#55404D`、背景 `#F7F7F7` を指定 | `css/style.css` の `:root` は緑系 `--green:#435548`、背景 `--paper:#faf8f2` 等を採用し、`css/lp.css` ではLPの背景を白で指定 | 実画面を見ながらデザイン全体を見直したため |
| フォント・本文 | ガイドラインでは `Work Sans` と `Noto Sans JP`、本文15pxを基本とした | `css/style.css` で本文に `Noto Sans JP` 等、見出しに明朝体の変数を指定。`css/lp.css` の本文は16px、行間1.9 | 初期実装の文字が読みにくいと感じ、参考LPも示して可読性を優先したため |
| ボタン | ガイドラインではプラム色の主要CTA | `css/style.css` で `.cta` は黒に近い `#292929` の背景、角丸を指定 | 実装中のデザイン再検討。|
| レスポンシブ | PC・スマホの両方に対応 | CSSに複数の `@media` を設定し、スマホ向けメニュー・固定予約CTA等を記述 | ChromeのデベロッパーツールでPC・iPhoneの表示を確認して調整 |
| デモの明示 | 学習用予約画面（外部サービスとは非連携） | 架空サイトの確認ダイアログ、予約フォームの注意文、完了時の非予約表示を実装 | 実際のサービス・予約受付と誤認されないようにするため |


### AIを使った制作・修正の流れ

1. ChatGPTで企画提案書からデザインガイドラインまでの資料を作成
2. 資料とFigmaのデザイン画像をCodexへ提示し、Webサイトのたたき台を作成
3. VS Codeでセクションごとに修正
4. ChromeデベロッパーツールでPC・iPhoneの表示を確認
5. 文章で伝えにくい修正は参考LP画像を添付し、Codexへ依頼
6. 初期設計との差異と変更理由をこのREADMEへ記録

### 制作を通して得た学び

AIに参照資料を渡すことで実装の出発点を作りやすくなる一方、ブラウザでの確認を通じて初期設計と異なる改善案が生じる。生成物を無条件に完成品とは考えず、利用者の視点で表示を確かめ、なぜ変更したかを残すことが重要だと学んだ。

## 関連資料

- `docs/`  
  ①企画提案書：inimu_proposal_v1_2.docx  
  ②マーケットリサーチ：inimu_market_research_v1_3.docx  
  ③ペルソナシート：inimu_persona_sheet_v1_1.docx  
  ④サイトマップ：inimu_sitemap_v1_0.docx  
  ⑥デザインガイドライン：inimu_design_guideline_v1_1.docx
- `inimu_wireframe/images/wireframe`  
  ⑤ワイヤーフレーム：LMS成果物よりFigamリンク共有済み

## 注意事項

本リポジトリは職業訓練で作成した学習用の架空サイトです。実店舗の正式な予約・決済・会員管理などの機能は備えていません。
