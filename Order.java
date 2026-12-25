import java.util.ArrayList;

public class Order implements Discountable {
    private ArrayList<MenuItem> items;

    public Order() {
        items = new ArrayList<MenuItem>();
    }

    public void addItem(MenuItem item) {
        if (item.isAvailable()) {
            items.add(item);
            System.out.println(item.getName() + " をついかしました (" + item.getPrice() + "円)");
        } else {
            System.out.println(item.getName() + " はうりきれです。ついかできません。");
        }
    }

    public ArrayList<MenuItem> getItems() {
        return items;
    }

    @Override
    public int calculateDiscount(int subTotal) {
        if (subTotal >= 3000) {
            return subTotal / 10;
        } else {
            return 0;
        }
    }

    public int totalPrice() {
        int sum = 0;
        for (int i = 0; i < items.size(); i++) {
            sum = sum + items.get(i).getPrice();
        }
        int discount = calculateDiscount(sum);
        return sum - discount;
    }

    public void printBill() {
        System.out.println("===== おかいけい =====");
        int subTotal = 0;
        for (int i = 0; i < items.size(); i++) {
            MenuItem item = items.get(i);
            System.out.println((i + 1) + ". " + item.getName() + " : " + item.getPrice() + "円");
            subTotal = subTotal + item.getPrice();
        }
        int discount = calculateDiscount(subTotal);
        System.out.println("----------------------");
        System.out.println("小計: " + subTotal + "円");
        if (discount > 0) {
            System.out.println("割引(10%): -" + discount + "円");
        } else {
            System.out.println("割引: 0円");
        }
        System.out.println("合計: " + totalPrice() + "円");
        System.out.println("======================");
    }
}
