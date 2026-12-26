public class Main {
    public static void main(String[] args) {
        MenuItem pho = new Food("フォー・ボー", 1200, true, "麺類");
        MenuItem comTam = new Food("コムタム", 1400, true, "ご飯");
        MenuItem banhMi = new Food("バインミー", 900, true, "パン");
        MenuItem banhXeo = new Food("バインセオ", 1600, false, "焼き物");
        MenuItem coffee = new Drink("ベトナムコーヒー", 400, true, "M");
        MenuItem sinhto = new Drink("マンゴーシントー", 500, false, "L");

        MenuItem[] menu = { pho, comTam, banhMi, banhXeo, coffee, sinhto };
        System.out.println("===== メニュー =====");
        for (int i = 0; i < menu.length; i++) {
            menu[i].showInfo();
        }
        System.out.println();

        System.out.println("--- 注文1（3,000円未満 + 売り切れ） ---");
        Order order1 = new Order();
        order1.addItem(pho, 1);
        order1.addItem(banhMi, 1);
        order1.addItem(coffee, 1);
        order1.addItem(banhXeo, 1);
        order1.printBill();
        System.out.println();

        System.out.println("--- 注文2（3,000円ちょうど・10%割引 + 同じメニュー追加 + 売り切れ） ---");
        Order order2 = new Order();
        order2.addItem(pho, 1);
        order2.addItem(banhMi, 1);
        order2.addItem(banhMi, 1);
        order2.addItem(sinhto, 2);
        order2.printBill();
        System.out.println();

        System.out.println("--- 注文3（3,000円以上・10%割引 + 複数個） ---");
        Order order3 = new Order();
        order3.addItem(pho, 2);
        order3.addItem(comTam, 1);
        order3.addItem(coffee, 2);
        order3.printBill();
    }
}
