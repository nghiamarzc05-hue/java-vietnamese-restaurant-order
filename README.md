# ベトナム料理 注文アプリ（Java）

学校で学んでいるJavaのオブジェクト指向を実践するために作成した、ベトナム料理店の注文アプリです。  
コンソール版（`Main.java`）と、JDK標準の `HttpServer` でラップしたWeb版（`OrderWebServer.java`）の両方を収録しています。

## Live Demo

- **Web版（Oracle Cloud VPS）：** http://129.225.248.55:8080/

## 主な機能

- `MenuItem` を継承した `Food` / `Drink` クラスによるメニュー表現（多態性）
- `Discountable` インターフェースを `Order` に実装し、合計 **3,000円以上** で **10%割引**
- 売り切れ商品（`バインセオ`・`マンゴーシントー`）は注文に追加せず、通知を表示
- Web版ではチェックボックス注文と3パターンのワンクリック確認ボタンを用意

## ファイル構成

- `MenuItem.java` — メニュー項目の基底クラス（`name` / `price` / `available` / `showInfo()`）
- `Food.java` — `MenuItem` を継承した料理クラス（`category`）
- `Drink.java` — `MenuItem` を継承した飲み物クラス（`size`）
- `Discountable.java` — 割引計算インターフェース（`calculateDiscount(int subTotal)`）
- `Order.java` — `ArrayList<MenuItem>` で注文管理、`Discountable` を実装
- `Main.java` — コンソール動作確認用（3パターンの注文テスト）
- `OrderWebServer.java` — `com.sun.net.httpserver.HttpServer` による簡易Webサーバー

## ローカル実行方法

```bash
javac -encoding UTF-8 *.java

# コンソール版
java Main

# Web版（http://localhost:8080/）
java OrderWebServer
```
