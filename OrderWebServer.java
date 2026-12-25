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

public class OrderWebServer {
    private static MenuItem[] createMenu() {
        return new MenuItem[] {
            new Food("フォー・ボー", 1200, true, "めん"),
            new Food("コムタム", 1400, true, "ごはん"),
            new Food("バインミー", 900, true, "パン"),
            new Food("バインセオ", 1600, false, "やきもの"),
            new Drink("ベトナムコーヒー", 400, true, "M"),
            new Drink("マンゴーシントー", 500, false, "L")
        };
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

    private static void sendResponse(HttpExchange exchange, int status, String contentType, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.sendResponseHeaders(status, bytes.length);
        OutputStream os = exchange.getResponseBody();
        os.write(bytes);
        os.close();
    }

    private static String itemTypeLabel(MenuItem item) {
        if (item instanceof Food) {
            Food f = (Food) item;
            return "たべもの / " + f.getCategory();
        }
        if (item instanceof Drink) {
            Drink d = (Drink) item;
            return "のみもの / " + d.getSize() + "サイズ";
        }
        return "メニュー";
    }

    private static String renderPage(MenuItem[] menu, Order order, ArrayList<String> messages, String[] selectedFlags) {
        StringBuilder sb = new StringBuilder();
        sb.append("<!DOCTYPE html><html lang=\"ja\"><head><meta charset=\"UTF-8\">");
        sb.append("<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">");
        sb.append("<title>ベトナムりょうり 注文アプリ</title>");
        sb.append("<style>");
        sb.append("body{font-family:'Hiragino Sans','Yu Gothic',sans-serif;background:#f7f5f0;color:#222;margin:0;padding:24px;}");
        sb.append(".wrap{max-width:760px;margin:0 auto;}");
        sb.append("h1{margin:0 0 6px;font-size:26px;}");
        sb.append(".sub{color:#555;margin:0 0 20px;font-size:14px;}");
        sb.append(".card{background:#fff;border-radius:12px;padding:20px;margin-bottom:18px;box-shadow:0 2px 10px rgba(0,0,0,.06);}");
        sb.append("table{width:100%;border-collapse:collapse;}");
        sb.append("th,td{text-align:left;padding:10px 8px;border-bottom:1px solid #eee;font-size:15px;}");
        sb.append("th{font-size:13px;color:#666;}");
        sb.append(".badge{display:inline-block;padding:2px 8px;border-radius:999px;font-size:12px;font-weight:600;}");
        sb.append(".ok{background:#e6f6ec;color:#1b6e3c;}");
        sb.append(".ng{background:#fdeaea;color:#a12626;}");
        sb.append(".type{font-size:12px;color:#666;background:#f1efe9;padding:2px 8px;border-radius:6px;}");
        sb.append(".btn{background:#1f6f50;color:#fff;border:none;border-radius:8px;padding:11px 18px;font-size:15px;font-weight:600;cursor:pointer;}");
        sb.append(".btn:hover{background:#18583f;}");
        sb.append(".presets{display:flex;flex-wrap:wrap;gap:8px;margin-top:12px;}");
        sb.append(".pbtn{background:#fff;color:#1f6f50;border:1px solid #1f6f50;border-radius:8px;padding:8px 12px;font-size:13px;cursor:pointer;}");
        sb.append(".pbtn:hover{background:#eef7f3;}");
        sb.append(".msg-ok{color:#1b6e3c;margin:4px 0;font-size:14px;}");
        sb.append(".msg-ng{color:#a12626;margin:4px 0;font-size:14px;font-weight:600;}");
        sb.append(".bill{border-top:2px dashed #ccc;margin-top:12px;padding-top:12px;}");
        sb.append(".row{display:flex;justify-content:space-between;padding:4px 0;font-size:15px;}");
        sb.append(".total{font-size:20px;font-weight:700;color:#1f6f50;border-top:1px solid #ddd;margin-top:6px;padding-top:8px;}");
        sb.append(".actions{margin-top:16px;display:flex;gap:10px;align-items:center;}");
        sb.append("a.reset{color:#666;font-size:14px;text-decoration:none;}");
        sb.append("</style></head><body><div class=\"wrap\">");
        sb.append("<h1>ベトナムりょうり 注文アプリ</h1>");
        sb.append("<p class=\"sub\">Java OOP (MenuItem / Food / Drink / Discountable / Order) — 合計3000円いじょうで10%わりびき</p>");

        sb.append("<div class=\"card\"><h2>メニュー</h2>");
        sb.append("<form method=\"POST\" action=\"/order\">");
        sb.append("<table><thead><tr><th>えらぶ</th><th>しゅるい</th><th>りょうり名</th><th>ねだん</th><th>じょうたい</th></tr></thead><tbody>");
        for (int i = 0; i < menu.length; i++) {
            MenuItem item = menu[i];
            String checked = (selectedFlags != null && "1".equals(selectedFlags[i])) ? " checked" : "";
            sb.append("<tr>");
            sb.append("<td><input type=\"checkbox\" name=\"item\" value=\"").append(i).append("\"").append(checked).append("></td>");
            sb.append("<td><span class=\"type\">").append(escapeHtml(itemTypeLabel(item))).append("</span></td>");
            sb.append("<td><strong>").append(escapeHtml(item.getName())).append("</strong></td>");
            sb.append("<td>").append(item.getPrice()).append("円</td>");
            if (item.isAvailable()) {
                sb.append("<td><span class=\"badge ok\">あり</span></td>");
            } else {
                sb.append("<td><span class=\"badge ng\">うりきれ</span></td>");
            }
            sb.append("</tr>");
        }
        sb.append("</tbody></table>");
        sb.append("<div class=\"actions\"><button class=\"btn\" type=\"submit\">注文して会計する</button>");
        sb.append("<a class=\"reset\" href=\"/\">クリア</a></div></form>");

        sb.append("<div class=\"presets\">");
        sb.append("<form method=\"POST\" action=\"/order\"><input type=\"hidden\" name=\"item\" value=\"0\"><input type=\"hidden\" name=\"item\" value=\"2\"><input type=\"hidden\" name=\"item\" value=\"4\"><input type=\"hidden\" name=\"item\" value=\"3\"><button class=\"pbtn\" type=\"submit\">注文1: 3000円みまん + 売切</button></form>");
        sb.append("<form method=\"POST\" action=\"/order\"><input type=\"hidden\" name=\"item\" value=\"0\"><input type=\"hidden\" name=\"item\" value=\"1\"><input type=\"hidden\" name=\"item\" value=\"4\"><input type=\"hidden\" name=\"item\" value=\"5\"><button class=\"pbtn\" type=\"submit\">注文2: 3000円ちょうど・10%割引 + 売切</button></form>");
        sb.append("<form method=\"POST\" action=\"/order\"><input type=\"hidden\" name=\"item\" value=\"0\"><input type=\"hidden\" name=\"item\" value=\"1\"><input type=\"hidden\" name=\"item\" value=\"2\"><input type=\"hidden\" name=\"item\" value=\"4\"><button class=\"pbtn\" type=\"submit\">注文3: 3000円いじょう・10%割引</button></form>");
        sb.append("</div></div>");

        if (order != null) {
            sb.append("<div class=\"card\"><h2>おかいけい</h2>");
            if (messages != null && messages.size() > 0) {
                for (int i = 0; i < messages.size(); i++) {
                    String m = messages.get(i);
                    String cls = m.indexOf("うりきれ") >= 0 ? "msg-ng" : "msg-ok";
                    sb.append("<p class=\"").append(cls).append("\">").append(escapeHtml(m)).append("</p>");
                }
            } else {
                sb.append("<p class=\"sub\">メニューにチェックをいれてください。</p>");
            }

            ArrayList<MenuItem> ordered = order.getItems();
            int subTotal = 0;
            sb.append("<div class=\"bill\">");
            if (ordered.size() == 0) {
                sb.append("<div class=\"row\"><span>ついかされたりょうりはありません</span><span>0円</span></div>");
            } else {
                for (int i = 0; i < ordered.size(); i++) {
                    MenuItem it = ordered.get(i);
                    subTotal = subTotal + it.getPrice();
                    sb.append("<div class=\"row\"><span>").append(i + 1).append(". ").append(escapeHtml(it.getName())).append("</span><span>").append(it.getPrice()).append("円</span></div>");
                }
            }
            int discount = order.calculateDiscount(subTotal);
            int total = order.totalPrice();
            sb.append("<div class=\"row\" style=\"margin-top:8px;\"><span>小計</span><span>").append(subTotal).append("円</span></div>");
            if (discount > 0) {
                sb.append("<div class=\"row\"><span>割引(10%)</span><span>-").append(discount).append("円</span></div>");
            } else {
                sb.append("<div class=\"row\"><span>割引</span><span>0円</span></div>");
            }
            sb.append("<div class=\"row total\"><span>合計</span><span>").append(total).append("円</span></div>");
            sb.append("</div></div>");
        }

        sb.append("</div></body></html>");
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

        server.createContext("/order", new HttpHandler() {
            @Override
            public void handle(HttpExchange exchange) throws IOException {
                if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                    sendResponse(exchange, 200, "text/html; charset=UTF-8", renderPage(menu, null, null, null));
                    return;
                }
                String body = readBody(exchange);
                Order order = new Order();
                ArrayList<String> messages = new ArrayList<String>();
                String[] selectedFlags = new String[menu.length];

                if (body.length() > 0) {
                    String[] pairs = body.split("&");
                    for (int i = 0; i < pairs.length; i++) {
                        String[] kv = pairs[i].split("=", 2);
                        if (kv.length == 2) {
                            String key = URLDecoder.decode(kv[0], "UTF-8");
                            String val = URLDecoder.decode(kv[1], "UTF-8");
                            if ("item".equals(key)) {
                                try {
                                    int idx = Integer.parseInt(val);
                                    if (idx >= 0 && idx < menu.length) {
                                        MenuItem item = menu[idx];
                                        selectedFlags[idx] = "1";
                                        order.addItem(item);
                                        if (item.isAvailable()) {
                                            messages.add(item.getName() + " をついかしました (" + item.getPrice() + "円)");
                                        } else {
                                            messages.add(item.getName() + " はうりきれです。ついかできません。");
                                        }
                                    }
                                } catch (NumberFormatException ignore) {
                                }
                            }
                        }
                    }
                }

                sendResponse(exchange, 200, "text/html; charset=UTF-8", renderPage(menu, order, messages, selectedFlags));
            }
        });

        server.createContext("/", new HttpHandler() {
            @Override
            public void handle(HttpExchange exchange) throws IOException {
                sendResponse(exchange, 200, "text/html; charset=UTF-8", renderPage(menu, null, null, null));
            }
        });

        server.setExecutor(null);
        server.start();
        System.out.println("OrderWebServer started on http://0.0.0.0:" + port);
    }
}
