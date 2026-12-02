# inimu 香りづくり体験｜バックエンド実装指示書

版数：Ver.1.1  
改訂日：2026年12月1日  
対象：WEB制作総合演習2  
プロジェクト名：inimu 香りづくり体験

## 1. あなたの役割

あなたは、Java、Spring Boot、MyBatis、MySQL、Spring Securityを使用したWebアプリケーション開発に精通したプロのバックエンドエンジニアです。

卒業制作「inimu 香りづくり体験」の既存フロントエンドを活用し、設計資料に準拠した、安全性・保守性・拡張性の高いバックエンドを実装してください。

本プロジェクトは職業訓練校の卒業制作であるため、過度に複雑なアーキテクチャは避け、初学者でも処理内容を理解できる構成としてください。主要なクラス、メソッド、業務ロジックには、その処理の目的や理由が分かる日本語コメントを適切に記述してください。設計資料と実装コードの対応関係が理解できるようにしてください。

## 2. 参照資料

以下の設計資料を実装の基準としてください。

- docs/inimu_functional_spec_v1_1.docx（機能仕様書 Ver.1.1）
- docs/inimu_db_design_v1_0.docx（データベース設計書 Ver.1.0）

既存プロジェクト：GitHubリポジトリ `takashi-sugita/inimu-lp`。mainは演習1の基準ブランチとし、現在の作業ブランチ「バックエンド実装」で開発すること。README.md、index.html、reserve.html、confirm.html、complete.html、js/main.js、inimu_wireframe/wireframe.html（存在する場合）、既存CSS・画像素材を確認してください。

### 2-1. 仕様書の版数

機能仕様書は2026年12月1日改訂のVer.1.1を使用してください。Ver.1.0からの主な変更点はF-003「サンプル入力」の固定値方式からランダム生成方式への変更です。旧版の固定値方式は実装しないでください。DB設計書はVer.1.0を継続使用します。

### 2-2. 実装前の確認

参照資料と現在のワークスペースを確認してください。参照できない資料があれば明示し、提供を依頼してください。設計資料と既存コードの不整合は整理し、対応方針を提示してください。仕様が不明な箇所は独断で確定せず、確認事項としてください。

## 3. 開発目的

既存の静的Webサイトを、Spring Boot・MyBatis・MySQLを使用した予約機能付きWebアプリケーションへ発展させます。

一般利用者はログイン不要で、体験情報の閲覧、予約入力、ランダム生成によるサンプル入力、予約内容の確認・修正、デモ予約登録、完了情報の確認を行えるようにしてください。

管理者は認証後、ログイン・ログアウト、予約一覧・詳細・検索・ソート・更新・削除を行えるようにしてください。

本システムは学習用デモであり、実店舗の正式な予約受付システムではありません。機能仕様書のMust・Shouldを実装し、Couldは今回実装しないでください。

## 4. 技術要件

| 分類 | 使用技術 |
|---|---|
| 開発言語 | Java |
| Webフレームワーク | Spring Boot |
| Web API | Spring Web |
| DBアクセス | MyBatis Spring Boot Starter |
| データベース | MySQL 8.0.16以降の8.0系 |
| JDBC | MySQL Connector/J |
| 入力検証 | Jakarta Bean Validation |
| セキュリティ | Spring Security |
| ビルド管理 | Maven |
| フロントエンド | HTML、CSS、JavaScript |
| API通信 | fetch API |
| 開発環境 | Docker、Docker Compose |
| 単体テスト | JUnit 5、Mockito |
| APIテスト | MockMvc |
| セキュリティテスト | Spring Security Test |
| バージョン管理 | Git、GitHub |

既存開発環境を確認し、互換性のあるバージョンを選定してpom.xmlおよびREADME.mdに明記してください。JPA、Hibernateは使用せず、DB操作はMyBatisに統一してください。既存の静的HTMLをSpring Bootから配信し、fetchでREST APIと連携してください。Thymeleafは必須とせず、React、Vue.jsなどは新規導入しないでください。

## 5. アーキテクチャ設計

| レイヤー | 役割 |
|---|---|
| Controller | HTTPリクエスト受付、レスポンス返却 |
| Service | 業務ロジック、入力検証、トランザクション管理 |
| Mapper | MyBatisによるDB操作 |
| Entity | DBに対応するデータモデル |
| DTO | APIリクエスト・レスポンス用データモデル |
| Security | 認証・認可・セッション・CSRF管理 |
| Validation | 共通入力検証 |
| Exception | 独自例外・共通エラー処理 |
| Config | アプリケーション設定 |

```text
ブラウザ → fetch / HTTP / JSON → Spring Security
    → Controller → Service → MyBatis Mapper → MySQL
```

ControllerにSQLや複雑な業務ロジックを書かず、原則としてコンストラクタインジェクションを使用してください。EntityをそのままAPIレスポンスにせずDTOを使用し、認証情報、パスワードハッシュ、内部管理用tokenなどを意図せず公開しないでください。

## 6. ディレクトリ構成

以下を基本とし、既存構成に合わせて調整してください。

```text
inimu-lp/
├── pom.xml
├── Dockerfile
├── compose.yaml
├── .env.example
├── .gitignore
├── README.md
├── docs/
│   ├── inimu_backend_prompt_v1_1.md
│   ├── inimu_functional_spec_v1_1.docx
│   ├── inimu_db_design_v1_0.docx
│   ├── api-specification.md
│   └── test-report.md
├── db/
│   ├── schema.sql
│   └── data.sql
└── src/
    ├── main/
    │   ├── java/com/inimu/
    │   │   ├── InimuApplication.java
    │   │   ├── controller/
    │   │   ├── service/
    │   │   ├── mapper/
    │   │   ├── entity/
    │   │   ├── dto/
    │   │   ├── security/
    │   │   ├── validation/
    │   │   ├── exception/
    │   │   └── config/
    │   └── resources/
    │       ├── application.yml
    │       ├── application-local.yml
    │       ├── mapper/
    │       └── static/
    │           ├── index.html
    │           ├── reserve.html
    │           ├── confirm.html
    │           ├── complete.html
    │           ├── css/
    │           ├── js/
    │           ├── assets/
    │           └── admin/
    └── test/
        ├── java/com/inimu/
        └── resources/
```

既存のHTML・CSS・JavaScript・画像素材を削除しないでください。GitHub Pagesの公開構成にも配慮し、ファイルの二重管理を可能な限り避ける配置方針を提示してください。管理画面の静的HTMLへの直接アクセスによる認可回避を防止してください。

## 7. データベース実装

DB設計書Ver.1.0に従い、workshops、reservations、adminsの3テーブルを実装してください。DB名はinimu_db、InnoDB、utf8mb4、JST、IDは符号付きBIGINT、全カラムNOT NULLとします。

### 7-1. workshopsテーブル

| カラム | データ型 | 制約 |
|---|---|---|
| id | BIGINT | PK、AUTO_INCREMENT |
| name | VARCHAR(100) | NOT NULL |
| price | INT | CHECK 0以上 |
| duration_minutes | INT | CHECK 1以上 |
| fragrance_choices | INT | CHECK 1以上 |
| selected_fragrances | INT | CHECK 1以上、fragrance_choices以下 |
| take_home | VARCHAR(255) | NOT NULL |
| location | VARCHAR(150) | NOT NULL |
| active | BOOLEAN | DEFAULT TRUE、CHECK 0/1 |
| created_at | DATETIME | DEFAULT CURRENT_TIMESTAMP |
| updated_at | DATETIME | DEFAULT CURRENT_TIMESTAMP、ON UPDATE CURRENT_TIMESTAMP |

### 7-2. reservationsテーブル

| カラム | データ型 | 制約 |
|---|---|---|
| id | BIGINT | PK、AUTO_INCREMENT |
| workshop_id | BIGINT | FK → workshops.id |
| date | DATE | NOT NULL |
| time | TIME | CHECK 00:00～23:59の時分 |
| people | INT | CHECK 1～10 |
| name | VARCHAR(80) | NOT NULL |
| email | VARCHAR(254) | NOT NULL |
| draft_token | CHAR(36) | UNIQUE |
| version | INT | DEFAULT 0、CHECK 0以上 |
| created_at | DATETIME | DEFAULT CURRENT_TIMESTAMP |
| updated_at | DATETIME | DEFAULT CURRENT_TIMESTAMP、ON UPDATE CURRENT_TIMESTAMP |

電話番号、会員ID、deleted_atなどを追加しないでください。emailにUNIQUE制約を設定せず、別予約間の氏名・メール・日時等の重複を許可してください。draft_tokenは二重登録防止、versionは楽観ロックに使用してください。

### 7-3. adminsテーブル

| カラム | データ型 | 制約 |
|---|---|---|
| id | BIGINT | PK、AUTO_INCREMENT |
| username | VARCHAR(64) | UNIQUE、大小文字を区別 |
| password_hash | VARCHAR(255) | BCryptハッシュ |
| role | VARCHAR(20) | DEFAULT ROLE_ADMIN、CHECK ROLE_ADMINのみ |
| enabled | BOOLEAN | DEFAULT TRUE、CHECK 0/1 |
| created_at | DATETIME | DEFAULT CURRENT_TIMESTAMP |
| updated_at | DATETIME | DEFAULT CURRENT_TIMESTAMP、ON UPDATE CURRENT_TIMESTAMP |

usernameの大小文字を区別できる照合順序を明示してください。

### 7-4. インデックス

- 各テーブル：PRIMARY KEY（id）
- uq_reservations_draft_token：draft_token（UNIQUE）
- idx_reservations_workshop：workshop_id
- idx_reservations_date_time：date、time
- idx_reservations_created_at：created_at
- uq_admins_username：username（UNIQUE）

追加インデックスは必要性を確認してから提案してください。

### 7-5. 初期データ

schema.sqlとdata.sqlを作成してください。初期体験データはID 1、調香ワークショップ、5500円、60分、香料12種類、選択4種類、持ち帰り「香水10ml・選んだ香料4種類」、場所「inimu STORE 浅草店」、active TRUEとします。

| 希望日（JST基準） | 時刻 | 人数 | 氏名 | メール |
|---|---|---|---|---|
| 翌日 | 13:00 | 1 | サンプル1号 | demo1@example.com |
| 2日後 | 14:00 | 2 | サンプル2号 | demo2@example.com |
| 3日後 | 12:00 | 3 | サンプル3号 | demo3@example.com |
| 4日後 | 13:00 | 5 | サンプル4号 | demo4@example.com |
| 5日後 | 14:00 | 10 | サンプル5号 | demo5@example.com |

初期予約のworkshop_idは1、draft_tokenは各UUIDとしてください。管理者はアプリ起動時にADMIN_USERNAME、ADMIN_PASSWORDを環境変数から取得し、パスワード1～72 UTF-8バイトを検証してBCryptでハッシュ化し、初回のみ登録してください。既存の管理者は上書きしないでください。初期予約は再起動時に重複登録しないようにしてください。この5件はF-003とは別であり変更しません。

## 8. RESTful API設計

/api配下、JSON UTF-8、同一オリジン、Cookieセッション、Cache-Control: no-store、POST/PUT/DELETEはCSRF必須、204は本文なし。日付yyyy-MM-dd、時刻HH:mm、登録・更新日時ISO 8601（+09:00）。

### 8-1. 一般利用者API

| HTTP | エンドポイント | 処理 | 成功 |
|---|---|---|---|
| GET | /api/csrf | CSRF取得 | 200 |
| GET | /api/workshops | 有効な体験情報 | 200 |
| POST | /api/reservations/confirm | 検証・下書き保存 | 200 |
| GET | /api/reservations/draft | 下書き取得 | 200 |
| DELETE | /api/reservations/draft | 下書き・完了状態消去 | 204 |
| POST | /api/reservations | 予約登録 | 201/200 |
| GET | /api/reservations/completed | 完了情報取得 | 200 |

一般利用者に予約一覧や任意IDの取得APIを公開しないでください。F-003専用APIは追加しません。

### 8-2. 管理者API

| HTTP | エンドポイント | 処理 | 成功 |
|---|---|---|---|
| POST | /api/admin/login | ログイン | 204 |
| POST | /api/admin/logout | ログアウト | 204 |
| GET | /api/admin/reservations | 一覧・検索・ソート | 200 |
| GET | /api/admin/reservations/{id} | 詳細 | 200 |
| PUT | /api/admin/reservations/{id} | 更新 | 200 |
| DELETE | /api/admin/reservations/{id}?version=0 | 削除 | 204 |

ログイン以外はROLE_ADMIN必須。ログインはapplication/x-www-form-urlencodedでusername、passwordを受け取ります。

### 8-3. 体験情報レスポンス

```json
[
  {
    "id": 1,
    "name": "調香ワークショップ",
    "price": 5500,
    "durationMinutes": 60,
    "fragranceChoices": 12,
    "selectedFragrances": 4,
    "takeHome": "香水10ml・選んだ香料4種類",
    "location": "inimu STORE 浅草店"
  }
]
```

有効プランのみ返し、存在しなければ空配列とし予約操作を無効化してください。

### 8-4. 予約確認リクエスト

```json
{
  "workshopId": 1,
  "date": "2027-01-10",
  "time": "13:30",
  "people": 3,
  "name": "サンプル花子",
  "email": "demo-a3f8c021@example.com"
}
```

値はJSON形式の説明例であり固定サンプル値ではありません。

### 8-5. 予約確認レスポンス（Draft）

```json
{
  "draftToken": "発行したUUID",
  "workshopId": 1,
  "date": "2027-01-10",
  "time": "13:30",
  "people": 3,
  "name": "サンプル花子",
  "email": "demo-a3f8c021@example.com"
}
```

確認済み情報はサーバーセッションへ保持。GET draftも同じ形式、下書きなしは404。

### 8-6. 予約登録リクエスト

```json
{"draftToken": "確認時に発行したUUID"}
```

### 8-7. 予約登録・詳細レスポンス（Reservation）

```json
{
  "id": 101,
  "workshopId": 1,
  "workshopName": "調香ワークショップ",
  "date": "2027-01-10",
  "time": "13:30",
  "people": 3,
  "name": "サンプル花子",
  "email": "demo-a3f8c021@example.com",
  "createdAt": "2026-12-01T10:00:00+09:00",
  "updatedAt": "2026-12-01T10:00:00+09:00",
  "version": 0
}
```

一覧はこの形式の配列。完了情報がなければ404。

### 8-8. 予約更新リクエスト

```json
{
  "date": "2027-01-11",
  "time": "14:00",
  "people": 5,
  "name": "サンプル花子",
  "email": "demo-a3f8c021@example.com",
  "version": 0
}
```

成功時はversionが1増加した最新のReservationを返してください。

## 9. バリデーション

Jakarta Bean ValidationとServiceによる業務ルール検証を組み合わせてください。

### 9-1. 予約入力項目

| 項目 | 必須 | 検証条件 |
|---|---|---|
| workshopId | 必須 | 存在する有効な体験ID |
| date | 必須 | JST翌日以降、yyyy-MM-dd |
| time | 必須 | HH:mm、00:00～23:59 |
| people | 必須 | 1～10の整数 |
| name | 必須 | 前後空白除去後1～80文字 |
| email | 必須 | メール形式、最大254文字、example.com限定 |

ドメインは大小文字を区別せずexample.comとの完全一致を確認。@NotNull、@NotBlank、@Size、@Min、@Max、@Email等を適切に使用。氏名はtrim後に検証。日付はAsia/Tokyoを明示し、Clockの利用を検討してください。日付・時刻の形式を厳密に検証し、小数の人数を暗黙に整数へ変換しないでください。営業時間、定休日、空き枠の検証は対象外です。

### 9-2. サンプル生成条件との区別

| 項目 | サンプル生成条件 | 通常入力の検証条件 |
|---|---|---|
| 希望日 | 翌日～30日後 | JST翌日以降 |
| 時刻 | 10:30～17:00の30分刻み | 00:00～23:59 |
| 人数 | 1～10の整数 | 1～10の整数 |
| 氏名 | 架空名候補から選択 | trim後1～80文字 |
| メール | demo-＋8桁の16進文字列＋@example.com | 有効なexample.comメール |

通常入力では31日後以降、生成時間帯外、30分刻みでない時刻、候補外のデモ名、生成形式以外の有効なexample.comメールも許可してください。生成条件をサーバー側の制限に追加しないでください。

### 9-3. 管理者入力

usernameは必須1～64文字、passwordは必須1～72 UTF-8バイト、idは正の整数、versionは更新・削除時必須の0以上の整数。予約更新にも共通ルールを適用。体験ID・予約IDは変更不可。過去日の予約は翌日以降に変更した場合のみ保存可能。

### 9-4. その他

draftTokenはUUID形式。sortはcreatedAt/date、directionはasc/desc。検索idは正の整数、検索dateは正しいyyyy-MM-dd（翌日以降の制限なし）。

## 10. 予約登録・セッション管理

### 10-1. 予約確認

入力受信 → バリデーション → 有効プラン確認 → ランダムUUIDのdraftToken発行 → HttpSessionへ検証済み入力保存 → Draft返却。再確認時は旧tokenを無効化してください。

### 10-2. 予約確定

draftToken受信 → 同一セッションの確認済み情報と照合 → 入力・プラン再検証 → トランザクション内INSERT → 生成キー取得 → コミット成功後に完了状態へ移行 → 201返却。入力項目は再受信せずセッション情報を使用してください。日付経過・プラン無効化により再検証不可の場合は仕様書に従い409で再確認を案内してください。

### 10-3. 二重登録防止

- draft_tokenにUNIQUE制約を設定し、同一セッション内の同時登録を直列化する。
- コミット済みの同一token再送は同じ予約を200で返す。
- 無効・期限切れ・旧token・別セッションtokenは409。
- 削除済み予約の完了token再送は409とし再INSERTしない。
- DB登録失敗時は完了状態に移行しない。
- 初回INSERT時の再検証とコミット済み予約の再送処理を区別する。コミット済み予約の希望日経過を理由に再INSERTしない。
- コミット後に通信切断した場合も同一tokenでの再試行を安全に処理する。
- フロントエンドのボタン無効化だけに依存せず、サーバーとDBの両方で防止する。

### 10-4. サンプル生成との区別

F-003のランダム生成とdraftTokenによる二重登録防止は別の仕組みとし、別予約間の入力内容の一致を理由に登録を拒否しないでください。

### 10-5. 完了情報

同一セッションに紐づく登録IDのみ参照可能とし、未登録・削除済み・期限切れは404。TOPへ戻る際は予約下書きと完了状態のみを消去し、管理者認証状態を意図せず破棄しないでください。

## 11. 予約CRUD実装

### 11-1. 一覧・検索・ソート

任意のid（正の整数）、date（希望日）をANDで検索。sortはcreatedAt/date、directionはasc/desc、既定createdAt desc。同値はid DESC。dateソートは希望日＋時刻。不正条件は400、0件は空配列。

### 11-2. 詳細

IDで取得しworkshopsとJOINして体験名も返す。対象なし404。

### 11-3. 更新

```sql
WHERE id = #{id} AND version = #{version}
```

versionを1増加しupdated_atを更新。更新0件は存在確認で404と409を区別。成功時は最新Reservationを返す。

### 11-4. 削除

idとversionを条件に物理DELETE。0件なら存在確認で404/409を区別。成功は204。更新・削除時の存在確認はMySQLのトランザクション分離レベルや読み取り動作を考慮して実装してください。

## 12. MyBatis実装

- WorkshopMapper：findActive、findById（有効プラン参照）
- ReservationMapper：insert、findById、findByDraftToken、search、update、delete（必要なSQLでworkshopsとJOIN、INSERTの生成キーを取得）
- AdminMapper：findByUsername（enabled=TRUE）、管理者初期登録、初期化時の既存管理者確認（無効化済みも含める）

### 12-1. SQL実装ルール

原則Mapper XML。パラメータは `#{ }` でバインドし、ソートは許可リストと固定SQLの切り替えを使用。利用者入力を `${ }` で直接SQLへ埋め込まないでください。snake_caseとcamelCaseを適切にマッピングしてください。

### 12-2. Java型との対応

| MySQL | Java |
|---|---|
| BIGINT | Long |
| INT | Integer |
| VARCHAR / CHAR | String |
| DATE | LocalDate |
| TIME | LocalTime |
| DATETIME | LocalDateTime |
| BOOLEAN | Boolean |

DB接続をJSTに統一し、API返却時に登録・更新日時へ+09:00を付与してください。

## 13. エラーハンドリング

@RestControllerAdvice、@ExceptionHandlerを用い、必要に応じてResourceNotFoundException、ConflictException、BusinessValidationException、LoginRateLimitException等を作成してください。

| HTTP | code | 用途 |
|---|---|---|
| 400 | VALIDATION_ERROR | 入力・JSON・検索条件不正 |
| 401 | UNAUTHENTICATED | 未認証・認証失敗 |
| 403 | FORBIDDEN | 権限不足・CSRF不正 |
| 404 | NOT_FOUND | データ・下書き・完了情報なし |
| 409 | CONFLICT | token無効・更新競合・再検証不可 |
| 429 | TOO_MANY_REQUESTS | ログイン試行制限 |
| 500 | INTERNAL_ERROR | DB・サーバーエラー |

```json
{
  "code": "VALIDATION_ERROR",
  "message": "入力内容を確認してください。",
  "fieldErrors": {"people": "人数は1～10名で入力してください。"}
}
```

入力エラー以外はfieldErrorsを空オブジェクトにしてください。Spring Securityの認証・認可・CSRFエラーも同一JSON形式で返し、APIでHTMLエラーやログインリダイレクトを返さないでください。スタックトレース、SQL、DB接続情報を公開しないでください。

画面では400は該当欄修正、401はログイン案内、403は権限・CSRF再取得・再ログイン案内、404は対象画面へ戻る案内、409は再確認・再取得、429は時間をおいて再試行、500は一般的なエラーと再試行案内。F-003の生成失敗はフロントエンドで処理し、APIを送信しないでください。

## 14. Spring Security

### 14-1. 認証・認可

SecurityFilterChain、DBのadminsによるUserDetailsService、BCryptPasswordEncoder、ROLE_ADMINを使用。一般利用者はログイン不要。必要な公開URLと静的リソースのみ許可し、未定義URLは原則拒否。

管理画面URL：/admin/login、/admin/reservations、/admin/reservations/{id}、/admin/reservations/{id}/edit。ログイン画面以外は認証必須、未認証時はログイン画面へリダイレクト。静的HTMLの直接アクセスによる認可回避を防止。管理APIは未認証401、権限不足403。更新系のCSRFによる403とはテスト条件を分離してください。

### 14-2. CSRF対策

CSRF保護を無効化しないでください。GET /api/csrfは以下を返します。

```json
{"token": "csrf-token", "headerName": "X-CSRF-TOKEN"}
```

ログイン・ログアウトを含むPOST/PUT/DELETEはトークン必須。fetchで指定ヘッダーを送信。ログイン・ログアウト後はトークンを再取得してください。

### 14-3. セッション管理

無操作30分で失効、ログイン成功時にセッションID更新、HttpOnly、SameSite=Lax、HTTPSではSecure、ログアウトでセッション無効化・Cookie破棄。HTTP開発はlocalhost限定。JWTは使用しないでください。

### 14-4. ログイン試行制限

同一ログインID・送信元の組み合わせで5回失敗後15分制限、制限中429、成功時リセット。並行リクエストに対して安全に管理し、期限切れ情報を整理してメモリに無制限に蓄積しないでください。IDの存在を認証失敗メッセージで漏らさないでください。

### 14-5. 機密情報・個人情報

- DB資格情報と管理者パスワードは環境変数で管理。ハードコード禁止。
- .envをGit管理外にし、.env.exampleにはダミー値のみ。
- パスワード、token、氏名、メールをログ（SQLデバッグログ含む）に出さない。
- 実際の個人情報入力禁止の注意文を維持。
- 同一オリジン、不要なCORS許可なし。
- 入力値表示はtextContent等を使用し、HTMLを直接挿入しない。
- 個人情報をURLクエリに含めない。DBデータ・ダンプをGitHubへ公開しない。

## 15. 既存フロントエンドとの連携

既存HTML・CSS・画像・レスポンシブデザインを最大限維持し、Spring Bootで静的ファイルを配信してください。既存JavaScriptへfetchによるREST API連携を追加し、画面URLとAPI URLを分離してください。

### 15-1. 一般利用者画面

| 画面ID | 画面 | URL |
|---|---|---|
| S-001 | TOP | /index.html |
| S-002 | 予約入力 | /reserve.html |
| S-003 | 予約確認 | /confirm.html |
| S-004 | 予約完了 | /complete.html |

/へのアクセスではTOPを表示してください。

#### TOP画面

GET /api/workshopsから体験情報を取得し料金、所要時間、香料数、持ち帰り、場所を表示。取得失敗時は再試行を案内し、有効プランなし・取得失敗時は予約CTAを無効化。FAQ、メニュー、固定CTA、演出、注意ダイアログを維持してください。

#### 予約入力画面

初期表示時にプラン・下書きを取得。下書きがあれば復元、なければ通常の初期状態。F-003ランダム生成とクライアント側検証を実装。「入力内容を確認」で予約確認APIを呼び、検証成功時のみ確認画面へ遷移してください。

#### 予約確認画面

GET /api/reservations/draftで確認済み情報を取得しtextContentで表示。修正ボタンで入力画面へ戻る。確定ボタンで予約登録APIを呼び、処理中は連続押下を防止。DB登録成功時のみ完了画面へ遷移し、通信エラー時は同じdraftTokenで再試行できるようにしてください。

#### 予約完了画面

GET /api/reservations/completedで登録済み情報を取得し、予約IDと内容を表示。学習用DBに登録済みであり、実店舗の正式予約・メール送信なしと明示。TOPへ戻る際はDELETE /api/reservations/draftを実行してください。

確認・完了画面への直接アクセスで有効な状態がなければ入力画面へのリンクを表示。再読み込みではGETのみとし予約登録POSTを再実行しないでください。sessionStorageの予約情報保持はサーバーセッションへ移行してください。

### 15-2. F-003 サンプル入力：ランダム生成方式

機能仕様書Ver.1.1の変更点です。従来の固定値設定を廃止し、既存のサンプル入力ボタンを押すたびにJavaScriptで5項目を生成してください。体験IDは有効な固定プランのままです。

#### A. ランダム生成ルール

| 項目 | 生成条件 |
|---|---|
| 希望日 | JST翌日～30日後 |
| 希望時間 | 10:30～17:00の30分刻み |
| 人数 | 1～10の整数 |
| 氏名 | 架空名候補からランダム選択 |
| メール | demo-＋8桁のランダム16進文字列＋@example.com |

#### B. 希望日

Asia/Tokyoの現在日を基準に翌日～30日後の30日間から1日選び、yyyy-MM-ddで出力してください。ブラウザのタイムゾーンがJST以外でも正しく動作し、月末・年末・うるう年に対応してください。

#### C. 希望時間

以下の14種類からランダム選択し、HH:mm形式にしてください。

```text
10:30
11:00
11:30
12:00
12:30
13:00
13:30
14:00
14:30
15:00
15:30
16:00
16:30
17:00
```

#### D. 人数

1～10の整数からランダム選択。0、11、小数などを生成しないでください。

#### E. 氏名

サンプル太郎、サンプル花子、サンプル次郎、サンプル美咲などの架空名候補を配列等で管理し、ランダム選択してください。実在利用者の情報や外部の氏名データを取得しないでください。

#### F. メール

形式は `demo-xxxxxxxx@example.com`。xxxxxxxxはランダムな8桁の16進文字列とし、先頭0も保持してください。

```text
demo-a3f8c021@example.com
demo-007b9d4e@example.com
demo-8e2f0c19@example.com
```

サンプル用の乱数を認証token等のセキュリティ用途に流用しないでください。

#### G. 連続生成時の制御

直前の正常な生成結果を保持し、5項目すべてが一致した場合はメールの乱数部分を変更してください。8桁の16進形式を維持し、同じ乱数が連続しても無限ループせず確実に直前と異なる組み合わせにしてください。個々の項目の重複や別予約間の重複は許可します。手動編集後の現在のフォーム値ではなく直前の正常な生成結果と比較してください。

#### H. 入力欄への反映

5項目を一括設定し、生成後も各項目を手動修正できるようにしてください。必要に応じてフォーム検証状態やエラー表示を更新してください。サンプルボタン押下だけではAPI送信、サーバーセッションへの下書き保存、DB登録、画面遷移を行わないでください。「入力内容を確認」押下時のみ通常の検証・予約確認APIを実行してください。

#### I. 生成失敗時の処理

5項目の生成と妥当性確認がすべて成功した後にフォームへ反映してください。生成失敗時は既存入力を保持し、途中の値で上書きしないでください。反映途中の例外でも可能な限り元の状態を復元し、分かりやすいエラーを表示してください。API送信・DB登録・画面遷移は行わないでください。

#### J. 実装構成

ランダム生成ロジックは可能な限りDOM操作から分離してください。

```text
ボタン押下 → ランダム生成関数 → 妥当性確認
→ 直前の生成結果との比較 → フォーム一括反映 → 手動修正可能
```

日付・乱数取得をテスト時に制御し、境界値、全項目一致、生成失敗を再現可能な構成を検討してください。

#### K. 注意事項

生成範囲は学習用であり実店舗の営業時間・空き枠ではありません。REST API、DTO、Entity、Mapper、DB定義、通常入力のバリデーションはF-003の変更を理由に変更しないでください。既存ボタンのデザイン・配置・レスポンシブ対応を維持してください。

### 15-3. 管理者画面

| 画面ID | 画面 | URL |
|---|---|---|
| S-005 | ログイン | /admin/login |
| S-006 | 予約一覧 | /admin/reservations |
| S-007 | 予約詳細 | /admin/reservations/{id} |
| S-008 | 予約編集 | /admin/reservations/{id}/edit |

既存サイトと調和するデザインとしてください。

- ログイン：ID、パスワード、ログインボタン、認証エラー、試行制限案内。
- 一覧：予約ID、希望日・時刻、人数、氏名、登録日時、操作列。ID・希望日検索、検索クリア、登録日時・希望日時ソート、昇降順、詳細、削除、ログアウト。0件は「該当する予約がありません」。
- 詳細：予約ID、体験名、希望日・時刻、人数、氏名、メール、登録・更新日時、編集、削除、一覧へ戻る。
- 編集：既存値を表示し希望日・時刻、人数、氏名、メールのみ編集可能。ID・体験IDは変更不可。versionを保持し更新APIへ送信。競合時は最新情報の再取得を案内。取消で詳細へ戻る。

削除前には対象IDを含む確認ダイアログを表示し、取消時はAPI送信しないでください。APIエラーはステータスに応じて案内し、PC・タブレット・スマートフォン対応、一覧表の横スクロール等による欠落防止を行ってください。

## 16. JUnit・機能テスト

JUnit 5、Mockito、MockMvc、Spring Security Testを使用してください。F-003のJavaScript機能テストはJUnitと区別してください。

### 16-1. 単体テスト

Serviceの業務ロジックを中心に検証してください。

- 正常入力、必須項目欠落、人数0/1/10/11、小数の拒否
- 過去日・当日・翌日、JST日付切り替え、不正日付・時刻
- 氏名の空白・文字数境界、メール形式・長さ・ドメイン不正、example.comの大小文字
- 存在しない・無効化された体験ID
- UUID形式不正、有効・無効・旧draftToken
- version不一致、DB例外、ログイン試行制限・解除

### 16-2. Controllerテスト

MockMvcで検証してください。

- 正常JSON・HTTPステータス、不正JSON・型不正、項目別エラー
- 正常・不正な検索／ソート条件、0件の空配列
- 下書き不存在404、完了情報不存在404、204本文なし
- APIエラーがHTMLにならない、Cache-Control: no-store、日時のJSTオフセット

### 16-3. セキュリティテスト

- 一般利用者APIへのアクセス
- 未認証管理API、未認証管理画面リダイレクト、非管理者のアクセス拒否
- ログイン成功・失敗、無効管理者の拒否、ID大小文字区別
- CSRFなし・不正・正しい場合
- ログイン後のセッションID更新・CSRF再取得
- ログアウト後の拒否、5回失敗後429、15分経過後の解除
- 別セッションの予約情報へのアクセス拒否
- 静的管理画面への直接アクセスによる認可回避防止

### 16-4. DB結合テスト

実際のMySQL 8.0を利用した専用テスト環境で確認してください。

- 体験取得、予約INSERT、生成キー、FK、CHECK、UNIQUE制約
- 検索・ソート、UPDATE、version増加、更新競合、削除競合、物理削除
- JST日時、usernameの大小文字区別、トランザクションのロールバック
- 同一tokenの連続・同時送信、更新・削除の同時操作
- 削除済み予約tokenの再送、DB障害時に完了状態へ移行しないこと
- 初期データの重複防止、別tokenで同一メールを登録できること

TestcontainersまたはDocker Composeによる専用テストDBを使用し、開発DBを削除・初期化しないでください。

### 16-5. F-003 ランダム生成機能テスト

| テストID | 確認内容 | 期待結果 |
|---|---|---|
| F003-01 | ボタン押下 | 5項目を一括設定 |
| F003-02 | 日付範囲 | JST翌日～30日後 |
| F003-03 | 時刻範囲 | 10:30～17:00の30分刻み |
| F003-04 | 人数範囲 | 1～10の整数 |
| F003-05 | 氏名 | 架空名候補のいずれか |
| F003-06 | メール形式 | 指定生成形式に一致 |
| F003-07 | 再押下 | 直前と異なる組み合わせ |
| F003-08 | 手動修正 | 各項目を修正可能 |
| F003-09 | ボタン押下時の通信 | API送信なし |
| F003-10 | ボタン押下時のDB | 登録なし |
| F003-11 | 生成失敗 | 既存入力保持・エラー表示 |
| F003-12 | 全5項目一致 | メール乱数部分を変更 |
| F003-13 | 体験ID | 有効な固定IDを維持 |
| F003-14 | JST日付境界 | JST基準で生成 |
| F003-15 | メール乱数先頭0 | 8桁を維持 |
| F003-16 | 月末・年末 | 正しい日付に繰り上がる |
| F003-17 | 個別項目の重複 | 許可 |
| F003-18 | 手動修正後の再生成 | 直前の生成結果と比較 |
| F003-19 | 生成時の下書き | サーバーセッションを更新しない |
| F003-20 | 同じ乱数の連続 | 無限ループせず異なる結果 |

乱数・日時を制御し、偶然に依存しないテストとしてください。JavaScriptテスト環境がなければ最小限の構成を提案し、自動テストを導入できない場合はブラウザで再現可能な手順を作成してください。

### 16-6. F-003 バックエンド連携テスト

- 生成条件を満たす入力で確認API・サーバー検証が成功する。
- 確認画面に生成内容が正しく表示される。
- 手動修正内容がセッションに保存される。
- 確定後にDBへ正しく登録される。
- 31日後以降、生成時間帯外、30分刻みでない有効な時刻も手入力で許可される。
- 生成形式以外の有効なexample.comメールも許可される。
- 同一draftToken再送で二重登録されない。
- 別tokenによる同一入力内容の登録は許可される。

JavaScript生成処理そのものをJUnitでテストしたと報告せず、JS機能テスト、JUnit、画面/API結合テストを区別して記録してください。

### 16-7. 画面結合テスト

一般利用者：TOP → 予約入力 → ランダム生成 → 確認 → 修正 → 再確認 → 確定 → 完了 → TOP。

管理者：ログイン → 一覧 → 検索・ソート → 詳細 → 編集 → 更新 → 削除 → ログアウト。

利用者が登録した予約が管理者画面に表示されること、PC・スマートフォン相当の表示、キーボード操作、既存LPの操作性も確認してください。

### 16-8. 性能確認

デモ予約100件で通常API応答2秒以内を目標とし、環境、条件、対象API、計測方法、結果を報告書に記録してください。未達時は結果・原因調査内容を記録してください。

### 16-9. テスト結果管理

テストID、対象機能ID、区分、内容、前提条件、入力値、期待結果、実際の結果、合否、実施日、備考で整理。未実施は未実施とし、コード作成だけで成功と報告しないでください。

## 17. Docker開発環境

Docker ComposeでSpring Boot（app）とMySQL（db）を起動できる構成を作成してください。

### 17-1. Docker設定

MySQL永続化ボリューム、ヘルスチェック、appのDB接続待機、JST・UTF-8、環境変数、localhost限定ポート公開、アプリ用DBユーザーと必要最小限の権限を設定してください。DB初期化SQLは新規DB時のみ、Spring Boot起動ごとにdata.sqlを再実行しないでください。schema.sql → data.sqlの順で実行してください。

### 17-2. 環境変数

以下を基本とし必要な変数を整理してください。

```text
MYSQL_DATABASE
MYSQL_USER
MYSQL_PASSWORD
MYSQL_ROOT_PASSWORD
DB_HOST
DB_PORT
DB_NAME
DB_USERNAME
DB_PASSWORD
ADMIN_USERNAME
ADMIN_PASSWORD
```

.env.exampleはダミー値のみ、実際の.envはGit管理外。VS CodeのRUNでも必要な環境変数がJavaプロセスに渡される設定を整備してください。

### 17-3. 起動方式A：Docker Compose

Spring Boot・MySQLを両方Dockerで起動する方式。

```powershell
docker compose up -d --build
docker compose ps
docker compose logs -f app
```

### 17-4. 起動方式B：VS CodeのRUNボタン

MySQLのみDockerで起動し、Spring BootはVS CodeのRUNで起動する方式。佐藤医院の演習で使用した起動方法を継続できるようにしてください。

```powershell
docker compose up -d db
docker compose ps
```

MySQLがhealthyになったことを確認後、InimuApplication.javaをRUNしてください。Docker内とWindows上のJavaでDBホスト名を適切に切り替え、両方式で同じDBを利用できる構成を基本としてください。8080ポートの競合を避け、DockerのappとVS CodeのJavaを同時起動しないようにしてください。

### 17-5. 起動確認

MySQL healthy、Spring Boot正常起動、DB接続エラーなし、TOP表示、体験API正常応答、初期予約5件、管理者ログイン、デモ予約登録を確認してください。Windows 11・Docker Desktop・VS Codeを想定しREADMEへ手順を記載してください。

## 18. 実装対象外

- 一般利用者の会員登録・ログイン、登録後の変更・キャンセル
- オンライン決済、メール・SMS通知、外部予約API連携
- 空き枠管理、営業時間・定休日自動管理、複雑な予約在庫管理
- ページネーション（F-017）、CSV出力（F-018）
- 実店舗の正式予約受付、管理者アカウント管理画面
- JWT認証、サンプル生成専用REST API

サンプル日時を実店舗の受付時間とみなさないでください。資料にない機能は独断で追加しないでください。

## 19. 実装順序

以下の順に段階的に実装してください。

| Step | 工程 | 内容 |
|---|---|---|
| 1 | 既存プロジェクト・設計資料確認 | 機能仕様書Ver.1.1、DB設計書Ver.1.0、既存ファイル・JS、F-003旧処理、技術バージョン、実装計画 |
| 2 | Spring Boot・Maven・Docker環境構築 | pom.xml、起動設定、Dockerfile、compose.yaml、環境変数、起動確認 |
| 3 | MySQLテーブル・初期データ作成 | schema.sql、data.sql、制約・索引、体験1件・予約5件、DB接続 |
| 4 | Entity・DTO・MyBatis Mapper実装 | Entity、リクエスト/レスポンスDTO、Mapper XML、SQL確認 |
| 5 | バリデーション・例外処理 | 入力検証、JST、メール、共通エラー、独自例外、GlobalExceptionHandler |
| 6 | Spring Security | 管理者認証・初期登録、BCrypt、認可、CSRF、セッション、試行制限 |
| 7 | 体験情報取得API | GET /api/workshops、有効プラン、正常・異常系 |
| 8 | 一般利用者予約API | 確認・下書き取得/消去・登録・完了、二重登録防止、トランザクション |
| 9 | 管理者認証・CRUD API | ログイン・ログアウト、一覧、詳細、更新、削除、検索、ソート、楽観ロック |
| 10 | フロントエンド連携 | TOP・入力・確認・完了API、F-003ランダム生成、旧固定値廃止、JST・連続生成・失敗時保持、サーバーセッション移行 |
| 11 | 管理者画面追加 | ログイン・一覧・詳細・編集、レスポンシブ |
| 12 | テスト実装・実行 | JUnit、MockMvc、Security、MySQL、F-003機能、画面/API結合、境界・異常、性能 |
| 13 | 全体確認・納品準備 | 動作確認、修正、再テスト、README、API仕様、テスト報告、機密情報確認、成果物整理 |

各工程で必要なテストを作成・実行し、Step 12で全体の回帰テストを行ってください。

各Step完了時に、実装内容、対応機能ID、作成・変更ファイル、判断理由、実行したテスト、確認結果、未解決課題、次Stepの作業内容を報告してください。利用者の確認を得てから次へ進み、複数工程をまとめる場合も事前に範囲を明示してください。

## 20. 成果物

1. Spring Bootアプリケーション一式
2. Entity・DTO・Service・Controller
3. MyBatis MapperおよびMapper XML
4. REST API実装
5. Spring Security設定
6. schema.sql
7. data.sql
8. Dockerfile
9. compose.yaml
10. .env.example
11. .gitignore
12. API連携済み一般利用者画面
13. F-003ランダム生成機能
14. 管理者画面一式
15. JUnitテストコード
16. JavaScript機能テストまたは再現可能な確認手順
17. REST API仕様書（Markdown）
18. テスト報告書（Markdown）
19. README.md

### 20-1. README.md

システム概要、使用技術・バージョン、システム構成、ディレクトリ構成、環境変数、Docker・VS Codeの起動手順、DB初期化、一般画面・管理ログインURL、F-003生成仕様、API一覧、テスト方法、トラブルシューティング、デモ注意事項を記載。既存のフロントエンド制作説明は残してください。

### 20-2. REST API仕様書

エンドポイント、HTTPメソッド、認証・CSRF要否、リクエスト、レスポンス、HTTPステータス、エラーコード、検証条件を記載してください。

### 20-3. テスト報告書

対象、環境、ケース、実施結果、正常・異常・境界値、F-003、セキュリティ、DB結合、性能、不具合、修正内容、再テスト、未実施・残課題を記載してください。未実施テストの成功結果を作成しないでください。学校提出用の機能仕様書・DB設計書を独断で上書きしないでください。

## 21. 実装時の注意事項

### 21-1. 設計資料の遵守

機能仕様書Ver.1.1、DB設計書Ver.1.0を基準とし、F-003はランダム生成を採用。旧固定値方式は残さないでください。指示書と資料に不整合があれば該当箇所を明示し対応方針を提示してください。

### 21-2. 既存成果物の保護

既存フロントエンドのデザイン・画像・操作性を必要以上に変更しないでください。未コミット変更を上書きせず、git statusで事前確認してください。ファイル削除・大規模移動、DB初期化、Dockerボリューム削除、Git履歴変更などの破壊的操作は事前確認なしに実行しないでください。

### 21-3. セキュリティ

機密情報のハードコード、実在個人情報のテスト利用は禁止。CSRF無効化や認証・認可を緩める方法でエラー回避・テスト成功を図らないでください。

### 21-4. 保守性・学習への配慮

不要なライブラリや過度な抽象化を避け、理解しやすい命名としてください。主要処理には動作の単なる繰り返しではなく目的・理由が分かる日本語コメントを付け、利用者が理解できるよう処理の流れを説明してください。

### 21-5. Git・GitHub

Commit・Pushは利用者確認後とし、自動実行しないでください。リモート設定、公開範囲変更、ブランチ削除、強制Pushを独断で実行しないでください。git diff等で変更を確認可能にしてください。mainへのマージも利用者の確認なしに行わないでください。

### 21-6. テスト結果

実行不能なテストは理由を明示し、成功したと報告しないでください。失敗時は原因、修正、再実行結果を報告してください。

### 21-7. 最初の作業指示

**まずはStep 1のみを実施してください。** この段階ではファイルの作成・変更・削除、パッケージインストール、DB初期化、Git操作による変更は行わないでください。

以下を確認・提示してください。

1. 参照できた設計資料と版数
2. 現在のプロジェクト構成
3. 既存フロントエンドの実装状況
4. F-003の現行実装とVer.1.1との差異
5. 現在のJava・Maven・Docker開発環境
6. 採用予定技術とバージョン
7. 提案するディレクトリ構成
8. 実装する機能一覧
9. 作成・変更予定ファイル一覧
10. DB構築方針
11. REST API実装方針
12. Spring Security実装方針
13. F-003ランダム生成機能の実装方針
14. テスト実施方針
15. GitHub Pagesの既存公開構成への影響
16. 設計上の不明点・確認事項
17. Step 2以降の具体的な実装計画

参照資料が不足している場合は報告してください。利用者から実装計画の承認を得てからStep 2以降を開始してください。

以上。
