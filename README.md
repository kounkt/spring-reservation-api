# spring-reservation-api

**同じ時間に2件の予約が入らない**、会議室の予約 API です。
Java 21 と Spring Boot で作り、PostgreSQL と H2 の両方で自動の試験をしています。画面の見本も付いています。

## なぜ二重予約が起きるのか

「空いているかを見る」と「予約を入れる」の間に、別の人の予約が割り込むためです。1人で試している間は起きず、混み合った時にだけ起きます。

この見本では、予約の前に**部屋の行に鍵をかけます**（`select … for update`）。同じ部屋の予約は1件ずつ順番に進み、別の部屋の予約は待ちません。

効き目は、同じ時間の予約を20件同時に送って確かめました。

| | PostgreSQL 17 | H2 |
| --- | ---: | ---: |
| 鍵をかけない（2回試した結果） | 9件・6件 | 1件・2件 |
| **鍵をかける（このコード）** | **1件** | **1件** |

鍵なしの件数は、実行のたびに変わります。H2 だけで試すと1件に見えて見逃す事があるため、PostgreSQL でも必ず試験を回しています。鍵をかけた時の残り19件には「すでに予約が入っています」と返します。鍵を外した時の違いは [`check-no-lock` の枝](https://github.com/kounkt/spring-reservation-api/compare/main...check-no-lock)で見られます（この枝は試験が落ちるのが正しい結果です）。

PostgreSQL だけで使うなら、重なりをデータベース側でも禁じる「排他制約」を足すと、別のプログラムが直接書き込む時にも守れます。

![予約の画面。重なる時間を選ぶと理由が出る](docs/screen.png)

## 動かす

Java 21 が要ります（Maven は `mvnw` が用意します）。

```bash
./mvnw spring-boot:run
```

ブラウザで http://localhost:8080/ を開くと、予約の画面が出ます。何も設定しなければメモリの中の H2 で動き、止めると予約は消えます。

PostgreSQL で動かす時は、環境変数で渡します。

```bash
DB_URL=jdbc:postgresql://localhost:5432/reservation DB_USER=（ユーザー） DB_PASSWORD=（パスワード） ./mvnw spring-boot:run
```

表と見本の部屋は、起動した時に自動で作ります。

## API

| 操作 | 送り先 | 返事 |
| --- | --- | --- |
| 部屋の一覧 | `GET /api/rooms` | 200 |
| 予約の決まり | `GET /api/rules` | 200 |
| その日の予約 | `GET /api/reservations?roomId=1&date=2030-01-15` | 200 ／ 400 |
| 予約を1件見る | `GET /api/reservations/{id}` | 200 ／ 400 ／ 404 |
| 予約する | `POST /api/reservations` | 201 ／ 400 ／ 404 ／ 409 |
| 取り消す | `DELETE /api/reservations/{id}` | 204 ／ 400 ／ 404 |

```bash
curl -H 'Content-Type: application/json' \
  -d '{"roomId":1,"bookedBy":"見本 太郎","startAt":"2030-01-15T10:00","endAt":"2030-01-15T11:00"}' \
  http://localhost:8080/api/reservations
```

日時は日本時間で、分まで（`2030-01-15T10:00`）です。`Z` などの時差や秒が付いた日時は、9時間ずれるような読み違えを防ぐため断ります。

断る時は、理由を日本語で返します。

```json
{"messages":["その時間は、すでに予約が入っています"]}
```

## 予約の決まり

`src/main/resources/application.properties` で変えられます。

| 設定 | 初めの値 |
| --- | --- |
| `reservation.open` ／ `reservation.close` | 09:00 ／ 21:00 |
| `reservation.max-hours` | 4（時間） |
| `reservation.zone` | Asia/Tokyo |

前の予約が11時に終わるなら、次は11時ちょうどから入れられます。

## 試験

```bash
./mvnw test
```

33件の試験が、実際にサーバーを起動して HTTP で確かめます。重なり方5通り、同時20件、時刻の決まり7通り、取り消した後の空き、読み違えそうな日時、送り方の誤りなどです。**試験は予約の表を空にします。`DB_URL` に実データの場所を入れたまま回さないでください。**GitHub Actions では H2 と PostgreSQL 17 の両方で回し、組み立てた jar を起動して1回目が201、2回目が409になることも確かめています。

## 中身

| ファイル | 役割 |
| --- | --- |
| `ReservationService.java` | 予約の流れ（決まり → 鍵 → 空き → 保存）を1つの取引で行う |
| `ReservationRepository.java` | SQL |
| `ReservationRules.java` | 予約の決まり |
| `ApiErrors.java` | 断る時の返事の形をそろえる |
| `static/index.html` | 画面の見本 |

## 本番で使う前に足す物

これは見本です。**ログインが無いため、誰でも予約と取り消しができます。** 社内や店舗で使う時は、次を足します。

- ログインと、本人か管理者だけが取り消せる決まり
- 通信の暗号化（HTTPS）
- 予約した人への確認メール
- 変更と取り消しの記録、データの控え

## ライセンス

MIT License — © 2026 CHIERO Inc.
