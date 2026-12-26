public class MenuItem {
    private String name;
    private int price;
    private boolean available;

    public MenuItem(String name, int price, boolean available) {
        this.name = name;
        this.price = price;
        this.available = available;
    }

    public String getName() {
        return name;
    }

    public int getPrice() {
        return price;
    }

    public boolean isAvailable() {
        return available;
    }

    public void showInfo() {
        if (available) {
            System.out.println(name + " : " + price + "円 (在庫あり)");
        } else {
            System.out.println(name + " : " + price + "円 (売り切れ)");
        }
    }
}
