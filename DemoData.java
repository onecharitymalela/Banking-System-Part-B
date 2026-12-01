public final class DemoData {
    private DemoData() {}

    public static void load(Database database) {
        database.transaction(dao -> {
            if (dao.findCustomer("TELLER01") != null) {
                return null;
            }
            dao.addCustomer(new Customer("TELLER01", "Demo", "Teller", "Gaborone", "70000000",
                "teller@demo.test", "Demo contact", "TELLER"), Passwords.hash("Teller2026"));
            for (int number = 1; number <= 10; number++) {
                dao.addCustomer(new Customer(String.format("DEMO%02d", number), "Demo",
                    "Customer " + number, "Gaborone", String.format("700000%02d", number),
                    "customer" + number + "@demo.test", "Demo contact", "CUSTOMER"),
                    Passwords.hash("Demo2026"));
            }
            return null;
        });
    }
}
