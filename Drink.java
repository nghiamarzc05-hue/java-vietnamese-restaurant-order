public class Drink extends MenuItem {
    private String size;

    public Drink(String name, int price, boolean available, String size) {
        super(name, price, available);
        this.size = size;
    }

    public String getSize() {
        return size;
    }

    @Override
    public void showInfo() {
        if (isAvailable()) {
            System.out.println("[飲み物 / " + size + "サイズ] " + getName() + " : " + getPrice() + "円 (在庫あり)");
        } else {
            System.out.println("[飲み物 / " + size + "サイズ] " + getName() + " : " + getPrice() + "円 (売り切れ)");
        }
    }
}
