public class Main {
    public static void main(String[] args) {
        MenuItem pho = new Food("フォー・ボー", 1200, true, "めん");
        MenuItem comTam = new Food("コムタム", 1400, true, "ごはん");
        MenuItem banhMi = new Food("バインミー", 900, true, "パン");
        MenuItem banhXeo = new Food("バインセオ", 1600, false, "やきもの");
        MenuItem coffee = new Drink("ベトナムコーヒー", 400, true, "M");
        MenuItem sinhto = new Drink("マンゴーシントー", 500, false, "L");

        MenuItem[] menu = { pho, comTam, banhMi, banhXeo, coffee, sinhto };
        System.out.println("===== メニュー =====");
        for (int i = 0; i < menu.length; i++) {
            menu[i].showInfo();
        }
        System.out.println();

        System.out.println("--- ちゅうもん1 (3000円みまん + うりきれ) ---");
        Order order1 = new Order();
        order1.addItem(pho);
        order1.addItem(banhMi);
        order1.addItem(coffee);
        order1.addItem(banhXeo);
        order1.printBill();
        System.out.println();

        System.out.println("--- ちゅうもん2 (3000円ちょうど・10%わりびき + うりきれ) ---");
        Order order2 = new Order();
        order2.addItem(pho);
        order2.addItem(comTam);
        order2.addItem(coffee);
        order2.addItem(sinhto);
        order2.printBill();
        System.out.println();

        System.out.println("--- ちゅうもん3 (3000円いじょう・10%わりびき) ---");
        Order order3 = new Order();
        order3.addItem(pho);
        order3.addItem(comTam);
        order3.addItem(banhMi);
        order3.addItem(coffee);
        order3.printBill();
    }
}
