public class Food extends MenuItem {
    private String category;

    public Food(String name, int price, boolean available, String category) {
        super(name, price, available);
        this.category = category;
    }

    public String getCategory() {
        return category;
    }

    @Override
    public void showInfo() {
        if (isAvailable()) {
            System.out.println("[料理 / " + category + "] " + getName() + " : " + getPrice() + "円 (在庫あり)");
        } else {
            System.out.println("[料理 / " + category + "] " + getName() + " : " + getPrice() + "円 (売り切れ)");
        }
    }
}
