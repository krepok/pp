package washing;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Objects;

abstract class Entity {
    private int id;

    public Entity(int id) {
        this.id = id;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }
}

public class WashingMachine extends Entity {
    private String type;
    private String model;
    private double capacity;
    private int spinSpeed;
    private Date releaseDate;
    private double price;

    public WashingMachine() {
        super(0);
    }

    public WashingMachine(int id, String type, String model, double capacity, int spinSpeed, Date releaseDate, double price) {
        super(id);
        this.type = type;
        this.model = model;
        this.capacity = capacity;
        this.spinSpeed = spinSpeed;
        this.releaseDate = releaseDate;
        this.price = price;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        this.model = model;
    }

    public double getCapacity() {
        return capacity;
    }

    public void setCapacity(double capacity) {
        this.capacity = capacity;
    }

    public int getSpinSpeed() {
        return spinSpeed;
    }

    public void setSpinSpeed(int spinSpeed) {
        this.spinSpeed = spinSpeed;
    }

    public Date getReleaseDate() {
        return releaseDate;
    }

    public void setReleaseDate(Date releaseDate) {
        this.releaseDate = releaseDate;
    }

    public double getPrice() {
        return price;
    }

    public void setPrice(double price) {
        this.price = price;
    }

    public static WashingMachine parse(String line) {
        String[] p = line.split(";", -1);
        if (p.length != 7) {
            throw new IllegalArgumentException("Неверное количество полей");
        }

        MachineBuilder builder = new LineMachineBuilder();
        builder.buildId(p[0]);
        builder.buildType(p[1]);
        builder.buildModel(p[2]);
        builder.buildCapacity(p[3]);
        builder.buildSpinSpeed(p[4]);
        builder.buildReleaseDate(p[5]);
        builder.buildPrice(p[6]);
        return builder.build();
    }

    public String toLine() {
        String date = (releaseDate == null) ? "" : new SimpleDateFormat("dd.MM.yyyy").format(releaseDate);
        return String.join(";", String.valueOf(getId()), Objects.toString(type, ""), Objects.toString(model, ""), String.valueOf(capacity), String.valueOf(spinSpeed), date, String.valueOf(price));
    }

    @Override
    public String toString() {
        return "{id=" + getId() + ", type=" + type + ", model=" + model + ", capacity=" + capacity + ", spinSpeed=" + spinSpeed + ", releaseDate=" + (releaseDate == null ? "" : new SimpleDateFormat("dd.MM.yyyy").format(releaseDate)) + ", price=" + price + "}";
    }
}

abstract class MachineBuilder {
    public abstract void buildId(String value);

    public abstract void buildType(String value);

    public abstract void buildModel(String value);

    public abstract void buildCapacity(String value);

    public abstract void buildSpinSpeed(String value);

    public abstract void buildReleaseDate(String value);

    public abstract void buildPrice(String value);

    public abstract WashingMachine build();
}

class LineMachineBuilder extends MachineBuilder {
    private final WashingMachine machine = new WashingMachine();

    @Override
    public void buildId(String value) {
        try {
            int id = Integer.parseInt(value.trim());
            if (id <= 0) {
                throw new IllegalArgumentException("Недопустимое значение поля");
            }
            machine.setId(id);
        }
        catch (NumberFormatException e) {
            throw new IllegalArgumentException("Неверный формат числа или даты");
        }
    }

    @Override
    public void buildType(String value) {
        String type = value.trim();
        if (type.isEmpty()) {
            throw new IllegalArgumentException("Недопустимое значение поля");
        }
        machine.setType(type);
    }

    @Override
    public void buildModel(String value) {
        String model = value.trim();
        if (model.isEmpty()) {
            throw new IllegalArgumentException("Недопустимое значение поля");
        }
        machine.setModel(model);
    }

    @Override
    public void buildCapacity(String value) {
        try {
            double capacity = Double.parseDouble(value.trim());
            if (capacity <= 0) {
                throw new IllegalArgumentException("Недопустимое значение поля");
            }
            machine.setCapacity(capacity);
        }
        catch (NumberFormatException e) {
            throw new IllegalArgumentException("Неверный формат числа или даты");
        }
    }

    @Override
    public void buildSpinSpeed(String value) {
        try {
            int spinSpeed = Integer.parseInt(value.trim());
            if (spinSpeed <= 0) {
                throw new IllegalArgumentException("Недопустимое значение поля");
            }
            machine.setSpinSpeed(spinSpeed);
        }
        catch (NumberFormatException e) {
            throw new IllegalArgumentException("Неверный формат числа или даты");
        }
    }

    @Override
    public void buildReleaseDate(String value) {
        try {
            SimpleDateFormat format = new SimpleDateFormat("dd.MM.yyyy");
            format.setLenient(false);
            machine.setReleaseDate(format.parse(value.trim()));
        }
        catch (ParseException e) {
            throw new IllegalArgumentException("Неверный формат числа или даты");
        }
    }

    @Override
    public void buildPrice(String value) {
        try {
            double price = Double.parseDouble(value.trim());
            if (price < 0) {
                throw new IllegalArgumentException("Недопустимое значение поля");
            }
            machine.setPrice(price);
        }
        catch (NumberFormatException e) {
            throw new IllegalArgumentException("Неверный формат числа или даты");
        }
    }

    @Override
    public WashingMachine build() {
        return machine;
    }
}
