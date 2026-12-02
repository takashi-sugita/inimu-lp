# inimu REST API 仕様

2026-12-02時点。学習用デモのAPIであり、実店舗の予約・通知は行いません。URLは同一オリジンの `/api` 配下、JSONはUTF-8です。日付は `yyyy-MM-dd`、時刻は `HH:mm`、登録・更新日時はJSTのオフセット `+09:00` を含むISO 8601です。API応答は `Cache-Control: no-store`、204応答に本文はありません。

セッションはCookieで保持します。POST・PUT・DELETEは全てCSRF必須です。`GET /api/csrf` の `headerName` と `token` を後続の更新リクエストのヘッダーに指定してください。管理者ログインでセッションIDとCSRFトークンが変更されるため、ログイン後にCSRFを再取得してください。管理者ログアウトはセッションを破棄します。

## 共通の入力・エラー

予約項目は以下の条件を満たしてください。サンプル生成の範囲は通常入力の制限ではありません。

| 項目 | 条件 |
|---|---|
| workshopId | 必須、存在する有効な体験ID |
| date | 必須、厳密な `yyyy-MM-dd`、JSTの翌日以降 |
| time | 必須、厳密な `HH:mm`、00:00〜23:59 |
| people | 必須、1〜10の整数。小数や文字列は不可 |
| name | 必須、前後空白除去後1〜80文字 |
| email | 必須、メール形式、最大254文字、ドメインは大小文字を区別せず `example.com` に完全一致 |
| draftToken | UUID形式。同一セッションで確認されたもの |
| version | 更新・削除時必須、0以上の整数 |

APIエラーは次の形式です。`fieldErrors` は項目別エラーがない場合、空オブジェクトです。

```json
{"code":"VALIDATION_ERROR","message":"入力内容を確認してください。","fieldErrors":{"people":"人数は1～10名で入力してください。"}}
```

| HTTP | code | 主な原因 |
|---|---|---|
| 400 | VALIDATION_ERROR | 入力・JSON・型・パラメータ不正 |
| 401 | UNAUTHENTICATED | 管理者未認証、またはログイン失敗 |
| 403 | FORBIDDEN | 権限不足、CSRFなし・不正 |
| 404 | NOT_FOUND | 対象予約・下書き・完了情報がない |
| 409 | CONFLICT | 予約の再確認が必要、version競合 |
| 429 | TOO_MANY_REQUESTS | ログイン試行制限 |
| 500 | INTERNAL_ERROR | サーバーまたはDBの処理失敗 |

## エンドポイント一覧

| メソッド | パス | 管理者認証 | CSRF | 成功 | 処理 |
|---|---|---|---|---|---|
| GET | `/api/csrf` | 不要 | 不要 | 200 | トークン取得 |
| GET | `/api/workshops` | 不要 | 不要 | 200 | 有効体験の一覧 |
| POST | `/api/reservations/confirm` | 不要 | 必須 | 200 | 入力検証・下書き保存 |
| GET | `/api/reservations/draft` | 不要 | 不要 | 200 | 同一セッションの下書き |
| DELETE | `/api/reservations/draft` | 不要 | 必須 | 204 | 下書き・完了状態の消去 |
| POST | `/api/reservations` | 不要 | 必須 | 201 / 200 | 登録 / 同一tokenの再送 |
| GET | `/api/reservations/completed` | 不要 | 不要 | 200 | 同一セッションの完了情報 |
| POST | `/api/admin/login` | 不要 | 必須 | 204 | 管理者ログイン |
| POST | `/api/admin/logout` | 必須 | 必須 | 204 | 管理者ログアウト |
| GET | `/api/admin/reservations` | 必須 | 不要 | 200 | 一覧・検索・ソート |
| GET | `/api/admin/reservations/{id}` | 必須 | 不要 | 200 | 詳細 |
| PUT | `/api/admin/reservations/{id}` | 必須 | 必須 | 200 | 更新 |
| DELETE | `/api/admin/reservations/{id}?version=0` | 必須 | 必須 | 204 | 削除 |

## 一般利用者

### CSRF・体験

`GET /api/csrf` の例：

```json
{"token":"取得したCSRFトークン","headerName":"X-CSRF-TOKEN"}
```

`GET /api/workshops` は有効な体験のみを配列で返し、0件なら `[]` です。

```json
[{"id":1,"name":"調香ワークショップ","price":5500,"durationMinutes":60,"fragranceChoices":12,"selectedFragrances":4,"takeHome":"香水10ml・選んだ香料4種類","location":"inimu STORE 浅草店"}]
```

### 確認・下書き

`POST /api/reservations/confirm` は予約項目を検証し、セッションに下書きを保存します。以下の日付は形式の例です。

```json
{"workshopId":1,"date":"2027-01-10","time":"13:30","people":3,"name":"サンプル花子","email":"demo-a3f8c021@example.com"}
```

成功応答と `GET /api/reservations/draft` は次の形式です。下書きがない場合は404です。再確認時は新しいtokenを発行し、古いtokenを無効化します。

```json
{"draftToken":"123e4567-e89b-12d3-a456-426614174000","workshopId":1,"date":"2027-01-10","time":"13:30","people":3,"name":"サンプル花子","email":"demo-a3f8c021@example.com"}
```

`DELETE /api/reservations/draft` は予約の下書きと完了状態のみを消し、管理者認証は維持します。

### 登録・完了

`POST /api/reservations` に下書きのtokenのみを送信します。

```json
{"draftToken":"123e4567-e89b-12d3-a456-426614174000"}
```

初回登録は201、同じセッション・同じtokenの登録済み再送は200で同じ予約を返します。旧token、他セッションのtoken、登録済み予約の削除後の再送、再検証できない下書きは409です。DB失敗時は完了状態へ移行しません。

予約応答例：

```json
{"id":101,"workshopId":1,"workshopName":"調香ワークショップ","date":"2027-01-10","time":"13:30","people":3,"name":"サンプル花子","email":"demo-a3f8c021@example.com","createdAt":"2026-12-01T10:00:00+09:00","updatedAt":"2026-12-01T10:00:00+09:00","version":0}
```

`GET /api/reservations/completed` は同一セッションの登録済み情報のみ返し、未登録・消去済み・削除済みの場合は404です。一般利用者が任意の予約IDを取得するAPIはありません。

## 管理者

### ログイン・ログアウト

`POST /api/admin/login` は `application/x-www-form-urlencoded` の `username`、`password` を受け取ります。IDは大小文字を区別し、パスワードは1〜72 UTF-8バイトです。失敗5回後、同一ID・送信元の次の試行を15分間制限します。成功時は204、失敗時は401、制限時は429です。`POST /api/admin/logout` は管理者認証とCSRFが必要で、成功時204です。

### 一覧・詳細

`GET /api/admin/reservations` は予約応答の配列を返し、該当なしは `[]` です。任意の検索条件はANDで組み合わせます。

| クエリ | 値 |
|---|---|
| id | 正の整数 |
| date | 厳密な `yyyy-MM-dd`。過去日も検索可能 |
| sort | `createdAt` または `date`。省略時 `createdAt` |
| direction | `asc` または `desc`。省略時 `desc` |

`date` ソートは希望日・時刻を用い、同値の場合はID降順です。`GET /api/admin/reservations/{id}` は予約応答を返し、存在しなければ404です。

### 更新・削除

`PUT /api/admin/reservations/{id}` に変更項目と取得時の `version` を送ります。体験ID・予約IDは変更できません。成功時はversionを1増やした予約応答を返します。

```json
{"date":"2027-01-11","time":"14:00","people":5,"name":"サンプル花子","email":"demo@example.com","version":0}
```

`DELETE /api/admin/reservations/{id}?version=0` は対象を物理削除します。更新・削除の対象なしは404、取得後に他の操作でversionが変化した場合は409です。削除成功は204です。
