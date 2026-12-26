import java.util.ArrayList;

public class Order implements Discountable {
    private ArrayList<OrderItem> items;

    public Order() {
        items = new ArrayList<OrderItem>();
    }

    public void addItem(MenuItem item) {
        addItem(item, 1);
    }

    public void addItem(MenuItem item, int quantity) {
        if (quantity <= 0) {
            System.out.println("数量は1以上にしてください。");
            return;
        }

        if (item.isAvailable()) {
            for (int i = 0; i < items.size(); i++) {
                OrderItem existing = items.get(i);
                if (existing.getItem().getName().equals(item.getName())) {
                    existing.addQuantity(quantity);
                    System.out.println(item.getName() + " を " + quantity + "個追加しました（合計 " + existing.getQuantity() + "個）");
                    return;
                }
            }
            items.add(new OrderItem(item, quantity));
            System.out.println(item.getName() + " を " + quantity + "個カートに追加しました（" + item.getPrice() * quantity + "円）");
        } else {
            System.out.println(item.getName() + " は売り切れです。追加できません。");
        }
    }

    public void removeItem(int index) {
        if (index >= 0 && index < items.size()) {
            OrderItem removed = items.remove(index);
            System.out.println(removed.getItem().getName() + " をカートから削除しました。");
        }
    }

    public void updateQuantity(int index, int delta) {
        if (index >= 0 && index < items.size()) {
            OrderItem target = items.get(index);
            int nextQty = target.getQuantity() + delta;
            if (nextQty <= 0) {
                items.remove(index);
            } else {
                target.addQuantity(delta);
            }
        }
    }

    public void clear() {
        items.clear();
    }

    public ArrayList<OrderItem> getItems() {
        return items;
    }

    public int getSubTotal() {
        int sum = 0;
        for (int i = 0; i < items.size(); i++) {
            sum = sum + items.get(i).getSubtotal();
        }
        return sum;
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
        int sum = getSubTotal();
        int discount = calculateDiscount(sum);
        return sum - discount;
    }

    public void printBill() {
        System.out.println("===== お会計 =====");
        for (int i = 0; i < items.size(); i++) {
            OrderItem oi = items.get(i);
            System.out.println((i + 1) + ". " + oi.getItem().getName() + " × " + oi.getQuantity() + " : " + oi.getSubtotal() + "円");
        }
        int subTotal = getSubTotal();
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
