package bloodbank.storage;

import bloodbank.model.BloodGroup;
import bloodbank.model.BloodUnit;
import bloodbank.model.Donor;
import bloodbank.service.BloodBankService;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Plain-CSV persistence (donors.csv, units.csv). Writes go to a temp file first so a crash never corrupts data. */
public final class CsvStore {
    private CsvStore() {}

    public static void save(BloodBankService service, Path dir) throws IOException {
        Files.createDirectories(dir);
        List<String> donorLines = new ArrayList<>();
        donorLines.add("id,name,dob,weightKg,group,city,phone,lastDonation,donations");
        for (Donor d : service.allDonors())
            donorLines.add(String.join(",", d.getId(), d.getName(), d.getDob().toString(),
                    String.valueOf(d.getWeightKg()), d.getGroup().label(), d.getCity(), d.getPhone(),
                    d.getLastDonation() == null ? "" : d.getLastDonation().toString(),
                    String.valueOf(d.getDonationCount())));
        write(dir.resolve("donors.csv"), donorLines);

        List<String> unitLines = new ArrayList<>();
        unitLines.add("id,group,donorId,collectedOn,expiresOn");
        for (BloodUnit u : service.allUnits())
            unitLines.add(String.join(",", u.getId(), u.getGroup().label(), u.getDonorId(),
                    u.collectedOn().toString(), u.expiresOn().toString()));
        write(dir.resolve("units.csv"), unitLines);
    }

    public static void load(BloodBankService service, Path dir) throws IOException {
        List<Donor> donors = new ArrayList<>();
        List<BloodUnit> units = new ArrayList<>();
        Path dp = dir.resolve("donors.csv"), up = dir.resolve("units.csv");
        if (Files.exists(dp))
            for (String line : Files.readAllLines(dp).subList(1, Files.readAllLines(dp).size())) {
                if (line.isBlank()) continue;
                String[] f = line.split(",", -1);
                donors.add(new Donor(f[0], f[1], LocalDate.parse(f[2]), Integer.parseInt(f[3]),
                        BloodGroup.parse(f[4]), f[5], f[6], f[7].isEmpty() ? null : LocalDate.parse(f[7]),
                        Integer.parseInt(f[8])));
            }
        if (Files.exists(up))
            for (String line : Files.readAllLines(up).subList(1, Files.readAllLines(up).size())) {
                if (line.isBlank()) continue;
                String[] f = line.split(",", -1);
                units.add(new BloodUnit(f[0], BloodGroup.parse(f[1]), f[2], LocalDate.parse(f[3]), LocalDate.parse(f[4])));
            }
        service.restore(donors, units);
    }

    private static void write(Path target, List<String> lines) throws IOException {
        Path tmp = target.resolveSibling(target.getFileName() + ".tmp");
        Files.write(tmp, lines);
        Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
    }
}
