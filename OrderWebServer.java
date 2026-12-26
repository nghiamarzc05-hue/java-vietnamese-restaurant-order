import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;

public class OrderWebServer {
    private static class SessionData {
        Order cart = new Order();
        String flashMessage = null;
        boolean flashError = false;
        String confirmedReceiptHtml = null;
    }

    private static final HashMap<String, SessionData> SESSIONS = new HashMap<String, SessionData>();

    private static MenuItem[] createMenu() {
        return new MenuItem[] {
            new Food("フォー・ボー", 1200, true, "麺類"),
            new Food("コムタム", 1400, true, "ご飯"),
            new Food("バインミー", 900, true, "パン"),
            new Food("バインセオ", 1600, false, "焼き物"),
            new Drink("ベトナムコーヒー", 400, true, "M"),
            new Drink("マンゴーシントー", 500, false, "L")
        };
    }

    private static SessionData getSession(HttpExchange exchange) {
        String sessionId = null;
        List<String> cookies = exchange.getRequestHeaders().get("Cookie");
        if (cookies != null) {
            for (int i = 0; i < cookies.size(); i++) {
                String[] parts = cookies.get(i).split(";");
                for (int j = 0; j < parts.length; j++) {
                    String part = parts[j].trim();
                    if (part.startsWith("SESSION_ID=")) {
                        sessionId = part.substring("SESSION_ID=".length()).trim();
                        break;
                    }
                }
                if (sessionId != null && sessionId.length() > 0) {
                    break;
                }
            }
        }

        boolean isNew = false;
        if (sessionId == null || sessionId.length() == 0) {
            sessionId = UUID.randomUUID().toString();
            isNew = true;
        }

        SessionData data;
        synchronized (SESSIONS) {
            data = SESSIONS.get(sessionId);
            if (data == null) {
                if (SESSIONS.size() >= 500) {
                    SESSIONS.clear();
                }
                data = new SessionData();
                SESSIONS.put(sessionId, data);
                isNew = true;
            }
        }

        if (isNew) {
            exchange.getResponseHeaders().add("Set-Cookie", "SESSION_ID=" + sessionId + "; Path=/; HttpOnly; SameSite=Lax");
        }
        return data;
    }

    private static String escapeHtml(String s) {
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private static String readBody(HttpExchange exchange) throws IOException {
        InputStream in = exchange.getRequestBody();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[1024];
        int len;
        while ((len = in.read(buf)) != -1) {
            out.write(buf, 0, len);
            if (out.size() > 65536) {
                break;
            }
        }
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }

    private static HashMap<String, String> parseForm(String body) throws IOException {
        HashMap<String, String> map = new HashMap<String, String>();
        if (body == null || body.length() == 0) {
            return map;
        }
        String[] pairs = body.split("&");
        for (int i = 0; i < pairs.length; i++) {
            String[] kv = pairs[i].split("=", 2);
            if (kv.length == 2) {
                String key = URLDecoder.decode(kv[0], "UTF-8");
                String val = URLDecoder.decode(kv[1], "UTF-8");
                map.put(key, val);
            }
        }
        return map;
    }

    private static void sendResponse(HttpExchange exchange, int status, String contentType, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.sendResponseHeaders(status, bytes.length);
        OutputStream os = exchange.getResponseBody();
        os.write(bytes);
        os.close();
    }

    private static void redirect(HttpExchange exchange, String location) throws IOException {
        exchange.getResponseHeaders().set("Location", location);
        exchange.sendResponseHeaders(303, -1);
        exchange.close();
    }

    private static String itemTypeLabel(MenuItem item) {
        if (item instanceof Food) {
            Food f = (Food) item;
            return "料理 / " + f.getCategory();
        }
        if (item instanceof Drink) {
            Drink d = (Drink) item;
            return "飲み物 / " + d.getSize() + "サイズ";
        }
        return "メニュー";
    }

    private static String buildReceiptHtml(Order order) {
        ArrayList<OrderItem> ordered = order.getItems();
        StringBuilder r = new StringBuilder();
        r.append("<div class=\"card receipt-card\"><h2>お会計（注文確定）</h2>");
        r.append("<p class=\"msg-ok\">ご注文ありがとうございます！</p>");
        r.append("<div class=\"bill\">");
        for (int i = 0; i < ordered.size(); i++) {
            OrderItem oi = ordered.get(i);
            r.append("<div class=\"row\"><span>")
             .append(i + 1).append(". ")
             .append(escapeHtml(oi.getItem().getName()))
             .append(" × ").append(oi.getQuantity())
             .append("</span><span>").append(oi.getSubtotal()).append("円</span></div>");
        }
        int subTotal = order.getSubTotal();
        int discount = order.calculateDiscount(subTotal);
        int total = order.totalPrice();
        r.append("<div class=\"row\" style=\"margin-top:8px;\"><span>小計</span><span>").append(subTotal).append("円</span></div>");
        if (discount > 0) {
            r.append("<div class=\"row discount\"><span>割引(10%)</span><span>-").append(discount).append("円</span></div>");
        } else {
            r.append("<div class=\"row\"><span>割引</span><span>0円</span></div>");
        }
        r.append("<div class=\"row total\"><span>合計</span><span>").append(total).append("円</span></div>");
        r.append("</div></div>");
        return r.toString();
    }

    private static String renderPage(MenuItem[] menu, SessionData session) {
        String flashMessage;
        boolean flashError;
        String receiptHtml;
        ArrayList<OrderItem> cartSnapshot = new ArrayList<OrderItem>();
        int cartCount = 0;
        int subTotal;
        int discount;
        int total;

        synchronized (session) {
            flashMessage = session.flashMessage;
            flashError = session.flashError;
            session.flashMessage = null;
            session.flashError = false;
            receiptHtml = session.confirmedReceiptHtml;

            ArrayList<OrderItem> list = session.cart.getItems();
            for (int i = 0; i < list.size(); i++) {
                OrderItem oi = list.get(i);
                cartSnapshot.add(new OrderItem(oi.getItem(), oi.getQuantity()));
                cartCount = cartCount + oi.getQuantity();
            }
            subTotal = session.cart.getSubTotal();
            discount = session.cart.calculateDiscount(subTotal);
            total = session.cart.totalPrice();
        }

        StringBuilder sb = new StringBuilder();
        sb.append("<!DOCTYPE html><html lang=\"ja\"><head><meta charset=\"UTF-8\">");
        sb.append("<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">");
        sb.append("<title>ベトナム料理 注文アプリ</title>");
        sb.append("<style>");
        sb.append("body{font-family:'Hiragino Sans','Yu Gothic',sans-serif;background:#f7f5f0;color:#222;margin:0;padding:24px;}");
        sb.append(".wrap{max-width:820px;margin:0 auto;}");
        sb.append("h1{margin:0 0 6px;font-size:26px;}");
        sb.append("h2{margin:0 0 12px;font-size:20px;display:flex;align-items:center;gap:8px;}");
        sb.append(".sub{color:#555;margin:0 0 18px;font-size:14px;}");
        sb.append(".card{background:#fff;border-radius:12px;padding:20px;margin-bottom:18px;box-shadow:0 2px 10px rgba(0,0,0,.06);}");
        sb.append(".receipt-card{border:2px solid #1f6f50;}");
        sb.append("table{width:100%;border-collapse:collapse;}");
        sb.append("th,td{text-align:left;padding:10px 8px;border-bottom:1px solid #eee;font-size:14px;vertical-align:middle;}");
        sb.append("th{font-size:12px;color:#666;}");
        sb.append(".badge{display:inline-block;padding:2px 8px;border-radius:999px;font-size:12px;font-weight:600;}");
        sb.append(".ok{background:#e6f6ec;color:#1b6e3c;}");
        sb.append(".ng{background:#fdeaea;color:#a12626;}");
        sb.append(".count-badge{background:#1f6f50;color:#fff;border-radius:999px;padding:2px 10px;font-size:13px;}");
        sb.append(".type{font-size:12px;color:#666;background:#f1efe9;padding:2px 8px;border-radius:6px;white-space:nowrap;}");
        sb.append(".add-form{display:flex;align-items:center;gap:6px;}");
        sb.append(".stepper{display:inline-flex;align-items:center;border:1px solid #ccc;border-radius:6px;overflow:hidden;background:#fff;}");
        sb.append(".qbtn{width:28px;height:30px;border:none;background:#f3f1ec;color:#222;font-size:16px;font-weight:700;cursor:pointer;line-height:1;padding:0;}");
        sb.append(".qbtn:hover{background:#e4e0d6;}");
        sb.append(".qty-in{width:34px;height:30px;border:none;text-align:center;font-size:14px;font-weight:600;color:#222;padding:0;-moz-appearance:textfield;}");
        sb.append(".qty-in::-webkit-outer-spin-button,.qty-in::-webkit-inner-spin-button{-webkit-appearance:none;margin:0;}");
        sb.append(".cart-qty{display:inline-flex;align-items:center;gap:6px;}");
        sb.append(".cart-qty .qbtn{border:1px solid #ccc;border-radius:6px;width:26px;height:26px;font-size:15px;}");
        sb.append(".cart-qty span{min-width:34px;text-align:center;font-weight:600;}");
        sb.append(".btn{background:#1f6f50;color:#fff;border:none;border-radius:8px;padding:11px 20px;font-size:15px;font-weight:600;cursor:pointer;}");
        sb.append(".btn:hover{background:#18583f;}");
        sb.append(".btn-add{background:#1f6f50;color:#fff;border:none;border-radius:6px;padding:7px 12px;font-size:13px;font-weight:600;cursor:pointer;white-space:nowrap;}");
        sb.append(".btn-add:hover{background:#18583f;}");
        sb.append(".btn-sold{background:#b84343;color:#fff;border:none;border-radius:6px;padding:7px 12px;font-size:12px;font-weight:600;cursor:pointer;white-space:nowrap;}");
        sb.append(".btn-sold:hover{background:#943232;}");
        sb.append(".btn-del{background:#fff;color:#a12626;border:1px solid #e0b4b4;border-radius:6px;padding:4px 10px;font-size:12px;cursor:pointer;}");
        sb.append(".btn-del:hover{background:#fdeaea;}");
        sb.append(".btn-ghost{background:#fff;color:#555;border:1px solid #ccc;border-radius:8px;padding:10px 16px;font-size:14px;cursor:pointer;}");
        sb.append(".btn-ghost:hover{background:#f3f3f3;}");
        sb.append(".flash{padding:12px 16px;border-radius:10px;margin-bottom:16px;font-size:14px;font-weight:600;}");
        sb.append(".flash-ok{background:#e6f6ec;color:#1b6e3c;border:1px solid #b7e4c7;}");
        sb.append(".flash-ng{background:#fdeaea;color:#a12626;border:1px solid #f5c2c2;}");
        sb.append(".hint{background:#fff8e1;color:#8a6500;padding:8px 12px;border-radius:8px;font-size:13px;margin:10px 0;}");
        sb.append(".msg-ok{color:#1b6e3c;margin:0 0 10px;font-size:14px;font-weight:600;}");
        sb.append(".bill{border-top:2px dashed #ccc;margin-top:12px;padding-top:12px;}");
        sb.append(".row{display:flex;justify-content:space-between;padding:4px 0;font-size:15px;}");
        sb.append(".discount{color:#1b6e3c;font-weight:600;}");
        sb.append(".total{font-size:20px;font-weight:700;color:#1f6f50;border-top:1px solid #ddd;margin-top:6px;padding-top:8px;}");
        sb.append(".actions{margin-top:16px;display:flex;gap:10px;flex-wrap:wrap;align-items:center;}");
        sb.append(".empty{color:#777;font-size:14px;margin:8px 0;}");
        sb.append("</style></head><body><div class=\"wrap\">");
        sb.append("<h1>ベトナム料理 注文アプリ</h1>");
        sb.append("<p class=\"sub\">Java OOP (MenuItem / Food / Drink / Discountable / OrderItem / Order) — 合計3,000円以上で10%割引</p>");

        if (flashMessage != null) {
            String cls = flashError ? "flash flash-ng" : "flash flash-ok";
            sb.append("<div class=\"").append(cls).append("\">").append(escapeHtml(flashMessage)).append("</div>");
        }

        // Section 1: Menu
        sb.append("<div class=\"card\"><h2>メニュー</h2>");
        sb.append("<table><thead><tr><th>種類</th><th>商品名</th><th>価格</th><th>状態</th><th>数量・カート</th></tr></thead><tbody>");
        for (int i = 0; i < menu.length; i++) {
            MenuItem item = menu[i];
            sb.append("<tr>");
            sb.append("<td><span class=\"type\">").append(escapeHtml(itemTypeLabel(item))).append("</span></td>");
            sb.append("<td><strong>").append(escapeHtml(item.getName())).append("</strong></td>");
            sb.append("<td>").append(item.getPrice()).append("円</td>");
            if (item.isAvailable()) {
                sb.append("<td><span class=\"badge ok\">在庫あり</span></td>");
            } else {
                sb.append("<td><span class=\"badge ng\">売り切れ</span></td>");
            }
            sb.append("<td><form class=\"add-form\" method=\"POST\" action=\"/cart/add\">");
            sb.append("<input type=\"hidden\" name=\"item\" value=\"").append(i).append("\">");
            sb.append("<div class=\"stepper\">");
            sb.append("<button type=\"button\" class=\"qbtn\" onclick=\"stepQty(this,-1)\">−</button>");
            sb.append("<input class=\"qty-in\" type=\"number\" name=\"qty\" value=\"1\" min=\"1\" max=\"10\" readonly>");
            sb.append("<button type=\"button\" class=\"qbtn\" onclick=\"stepQty(this,1)\">+</button>");
            sb.append("</div>");
            if (item.isAvailable()) {
                sb.append("<button class=\"btn-add\" type=\"submit\">カートに追加</button>");
            } else {
                sb.append("<button class=\"btn-sold\" type=\"submit\">売り切れ確認</button>");
            }
            sb.append("</form></td>");
            sb.append("</tr>");
        }
        sb.append("</tbody></table></div>");

        // Section 2: Cart
        sb.append("<div class=\"card\"><h2>カート <span class=\"count-badge\">").append(cartCount).append("個</span></h2>");
        if (cartSnapshot.size() == 0) {
            sb.append("<p class=\"empty\">カートに商品は入っていません。上のメニューから選び、「カートに追加」を押してください。</p>");
        } else {
            sb.append("<table><thead><tr><th>商品名</th><th>単価</th><th>数量</th><th>小計</th><th></th></tr></thead><tbody>");
            for (int i = 0; i < cartSnapshot.size(); i++) {
                OrderItem oi = cartSnapshot.get(i);
                sb.append("<tr>");
                sb.append("<td><strong>").append(escapeHtml(oi.getItem().getName())).append("</strong></td>");
                sb.append("<td>").append(oi.getItem().getPrice()).append("円</td>");
                sb.append("<td><div class=\"cart-qty\">");
                sb.append("<form method=\"POST\" action=\"/cart/update\" style=\"margin:0;\"><input type=\"hidden\" name=\"index\" value=\"").append(i).append("\"><input type=\"hidden\" name=\"delta\" value=\"-1\"><button class=\"qbtn\" type=\"submit\">−</button></form>");
                sb.append("<span>").append(oi.getQuantity()).append("個</span>");
                sb.append("<form method=\"POST\" action=\"/cart/update\" style=\"margin:0;\"><input type=\"hidden\" name=\"index\" value=\"").append(i).append("\"><input type=\"hidden\" name=\"delta\" value=\"1\"><button class=\"qbtn\" type=\"submit\">+</button></form>");
                sb.append("</div></td>");
                sb.append("<td>").append(oi.getSubtotal()).append("円</td>");
                sb.append("<td style=\"text-align:right;\"><form method=\"POST\" action=\"/cart/remove\" style=\"margin:0;\">");
                sb.append("<input type=\"hidden\" name=\"index\" value=\"").append(i).append("\">");
                sb.append("<button class=\"btn-del\" type=\"submit\">削除</button></form></td>");
                sb.append("</tr>");
            }
            sb.append("</tbody></table>");

            sb.append("<div class=\"bill\">");
            sb.append("<div class=\"row\"><span>小計</span><span>").append(subTotal).append("円</span></div>");
            if (discount > 0) {
                sb.append("<div class=\"row discount\"><span>割引(10%)</span><span>-").append(discount).append("円</span></div>");
            } else {
                int remain = 3000 - subTotal;
                sb.append("<div class=\"row\"><span>割引</span><span>0円</span></div>");
                if (remain > 0) {
                    sb.append("<div class=\"hint\">あと <strong>").append(remain).append("円</strong> で <strong>10%割引</strong> になります！</div>");
                }
            }
            sb.append("<div class=\"row total\"><span>お支払い予定合計</span><span>").append(total).append("円</span></div>");
            sb.append("</div>");

            sb.append("<div class=\"actions\">");
            sb.append("<form method=\"POST\" action=\"/checkout\" style=\"margin:0;\"><button class=\"btn\" type=\"submit\">注文を確定する</button></form>");
            sb.append("<form method=\"POST\" action=\"/cart/clear\" style=\"margin:0;\"><button class=\"btn-ghost\" type=\"submit\">カートを空にする</button></form>");
            sb.append("</div>");
        }
        sb.append("</div>");

        // Section 3: Confirmed Receipt
        if (receiptHtml != null) {
            sb.append(receiptHtml);
        }

        sb.append("</div>");
        sb.append("<script>function stepQty(btn,delta){var inp=btn.parentNode.querySelector('.qty-in');var v=parseInt(inp.value,10)+delta;if(v<1)v=1;if(v>10)v=10;inp.value=v;}</script>");
        sb.append("</body></html>");
        return sb.toString();
    }

    public static void main(String[] args) throws Exception {
        int port = 8080;
        String envPort = System.getenv("PORT");
        if (envPort != null && envPort.trim().length() > 0) {
            port = Integer.parseInt(envPort.trim());
        }

        final MenuItem[] menu = createMenu();
        HttpServer server = HttpServer.create(new InetSocketAddress("0.0.0.0", port), 0);

        server.createContext("/health", new HttpHandler() {
            @Override
            public void handle(HttpExchange exchange) throws IOException {
                sendResponse(exchange, 200, "text/plain; charset=UTF-8", "OK\n");
            }
        });

        server.createContext("/cart/add", new HttpHandler() {
            @Override
            public void handle(HttpExchange exchange) throws IOException {
                if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                    redirect(exchange, "/");
                    return;
                }
                SessionData session = getSession(exchange);
                HashMap<String, String> form = parseForm(readBody(exchange));
                try {
                    int idx = Integer.parseInt(form.get("item"));
                    int qty = 1;
                    String qStr = form.get("qty");
                    if (qStr != null) {
                        qty = Integer.parseInt(qStr);
                    }
                    if (qty < 1) {
                        qty = 1;
                    }
                    if (qty > 10) {
                        qty = 10;
                    }
                    if (idx >= 0 && idx < menu.length) {
                        MenuItem item = menu[idx];
                        synchronized (session) {
                            session.confirmedReceiptHtml = null;
                            if (item.isAvailable()) {
                                session.cart.addItem(item, qty);
                                session.flashMessage = item.getName() + " を " + qty + "個カートに追加しました。";
                                session.flashError = false;
                            } else {
                                session.cart.addItem(item, qty);
                                session.flashMessage = item.getName() + " は売り切れです。追加できません。";
                                session.flashError = true;
                            }
                        }
                    }
                } catch (Exception ignore) {
                }
                redirect(exchange, "/");
            }
        });

        server.createContext("/cart/update", new HttpHandler() {
            @Override
            public void handle(HttpExchange exchange) throws IOException {
                if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                    redirect(exchange, "/");
                    return;
                }
                SessionData session = getSession(exchange);
                HashMap<String, String> form = parseForm(readBody(exchange));
                try {
                    int idx = Integer.parseInt(form.get("index"));
                    int delta = Integer.parseInt(form.get("delta"));
                    if (delta < 0) {
                        delta = -1;
                    } else if (delta > 0) {
                        delta = 1;
                    }
                    synchronized (session) {
                        ArrayList<OrderItem> list = session.cart.getItems();
                        if (delta != 0 && idx >= 0 && idx < list.size()) {
                            OrderItem target = list.get(idx);
                            String name = target.getItem().getName();
                            int nextQty = target.getQuantity() + delta;
                            if (nextQty > 99) {
                                session.flashMessage = name + " は99個までです。";
                                session.flashError = true;
                            } else {
                                session.cart.updateQuantity(idx, delta);
                                if (nextQty <= 0) {
                                    session.flashMessage = name + " をカートから削除しました。";
                                } else {
                                    session.flashMessage = name + " の数量を " + nextQty + "個 に変更しました。";
                                }
                                session.flashError = false;
                            }
                        }
                    }
                } catch (Exception ignore) {
                }
                redirect(exchange, "/");
            }
        });

        server.createContext("/cart/remove", new HttpHandler() {
            @Override
            public void handle(HttpExchange exchange) throws IOException {
                if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                    redirect(exchange, "/");
                    return;
                }
                SessionData session = getSession(exchange);
                HashMap<String, String> form = parseForm(readBody(exchange));
                try {
                    int idx = Integer.parseInt(form.get("index"));
                    synchronized (session) {
                        ArrayList<OrderItem> list = session.cart.getItems();
                        if (idx >= 0 && idx < list.size()) {
                            String name = list.get(idx).getItem().getName();
                            session.cart.removeItem(idx);
                            session.flashMessage = name + " をカートから削除しました。";
                            session.flashError = false;
                        }
                    }
                } catch (Exception ignore) {
                }
                redirect(exchange, "/");
            }
        });

        server.createContext("/cart/clear", new HttpHandler() {
            @Override
            public void handle(HttpExchange exchange) throws IOException {
                if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                    redirect(exchange, "/");
                    return;
                }
                SessionData session = getSession(exchange);
                synchronized (session) {
                    session.cart.clear();
                    session.flashMessage = "カートを空にしました。";
                    session.flashError = false;
                }
                redirect(exchange, "/");
            }
        });

        server.createContext("/checkout", new HttpHandler() {
            @Override
            public void handle(HttpExchange exchange) throws IOException {
                if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                    redirect(exchange, "/");
                    return;
                }
                SessionData session = getSession(exchange);
                synchronized (session) {
                    if (session.cart.getItems().size() == 0) {
                        session.flashMessage = "カートが空です。メニューから選んでください。";
                        session.flashError = true;
                    } else {
                        session.confirmedReceiptHtml = buildReceiptHtml(session.cart);
                        session.cart.clear();
                        session.flashMessage = "ご注文を確定しました！ありがとうございます。";
                        session.flashError = false;
                    }
                }
                redirect(exchange, "/");
            }
        });

        server.createContext("/", new HttpHandler() {
            @Override
            public void handle(HttpExchange exchange) throws IOException {
                SessionData session = getSession(exchange);
                sendResponse(exchange, 200, "text/html; charset=UTF-8", renderPage(menu, session));
            }
        });

        server.setExecutor(null);
        server.start();
        System.out.println("OrderWebServer started on http://0.0.0.0:" + port);
    }
}
