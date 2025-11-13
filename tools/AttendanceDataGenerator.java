import java.io.FileWriter;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Random;

/**
 * Generates sample attendance data in CSV format.
 * Usage: java AttendanceDataGenerator <numStudents> <numDays>
 * Example: java AttendanceDataGenerator 50 7
 * 
 * Generates attendance_sample.csv with attendance records for N students over D days.
 */
public class AttendanceDataGenerator {
    
    private static final String[] FIRST_NAMES = {
        "John", "Emma", "Michael", "Sophia", "William", "Olivia", "James", "Ava",
        "Robert", "Isabella", "David", "Mia", "Joseph", "Charlotte", "Charles", "Amelia",
        "Thomas", "Harper", "Daniel", "Evelyn", "Matthew", "Abigail", "Anthony", "Emily",
        "Mark", "Elizabeth", "Donald", "Sofia", "Steven", "Avery", "Paul", "Ella",
        "Andrew", "Scarlett", "Joshua", "Grace", "Kenneth", "Chloe", "Kevin", "Victoria",
        "Brian", "Riley", "George", "Aria", "Edward", "Lily", "Ronald", "Aubrey",
        "Timothy", "Zoey", "Jason", "Hannah", "Jeffrey", "Layla"
    };
    
    private static final String[] LAST_NAMES = {
        "Smith", "Johnson", "Williams", "Brown", "Jones", "Garcia", "Miller", "Davis",
        "Rodriguez", "Martinez", "Hernandez", "Lopez", "Gonzalez", "Wilson", "Anderson",
        "Thomas", "Taylor", "Moore", "Jackson", "Martin", "Lee", "Thompson", "White",
        "Harris", "Sanchez", "Clark", "Lewis", "Robinson", "Walker", "Young", "Allen",
        "King", "Wright", "Scott", "Torres", "Nguyen", "Hill", "Flores", "Green",
        "Adams", "Nelson", "Baker", "Hall", "Rivera", "Campbell", "Mitchell", "Carter"
    };
    
    public static void main(String[] args) {
        if (args.length != 2) {
            System.out.println("Usage: java AttendanceDataGenerator <numStudents> <numDays>");
            System.out.println("Example: java AttendanceDataGenerator 50 7");
            System.exit(1);
        }
        
        int numStudents = Integer.parseInt(args[0]);
        int numDays = Integer.parseInt(args[1]);
        
        System.out.println("Generating attendance data...");
        System.out.println("Students: " + numStudents);
        System.out.println("Days: " + numDays);
        
        generateAttendanceData(numStudents, numDays);
    }
    
    private static void generateAttendanceData(int numStudents, int numDays) {
        Random random = new Random();
        DateTimeFormatter dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd");
        
        try (FileWriter writer = new FileWriter("attendance_sample.csv")) {
            // Write CSV header
            writer.write("date,studentId,name,timestamp,status\n");
            
            // Generate student data
            String[] studentIds = new String[numStudents];
            String[] studentNames = new String[numStudents];
            
            for (int i = 0; i < numStudents; i++) {
                studentIds[i] = String.format("S%04d", i + 1);
                String firstName = FIRST_NAMES[random.nextInt(FIRST_NAMES.length)];
                String lastName = LAST_NAMES[random.nextInt(LAST_NAMES.length)];
                studentNames[i] = firstName + " " + lastName;
            }
            
            // Generate attendance records for the past N days
            LocalDate today = LocalDate.now();
            
            for (int day = 0; day < numDays; day++) {
                LocalDate date = today.minusDays(numDays - day - 1);
                String dateStr = date.format(dateFormatter);
                
                // Each student has 80-95% chance of attending
                for (int i = 0; i < numStudents; i++) {
                    int attendanceChance = random.nextInt(100);
                    
                    if (attendanceChance < 85) { // 85% attendance rate
                        // Generate random check-in time between 8 AM and 10 AM
                        int hour = 8 + random.nextInt(2);
                        int minute = random.nextInt(60);
                        int second = random.nextInt(60);
                        
                        LocalTime time = LocalTime.of(hour, minute, second);
                        ZonedDateTime timestamp = ZonedDateTime.of(date, time, ZoneOffset.UTC);
                        String timestampStr = timestamp.toInstant().toString();
                        
                        // Write CSV row
                        writer.write(String.format("%s,%s,%s,%s,Present\n",
                            dateStr,
                            studentIds[i],
                            studentNames[i],
                            timestampStr
                        ));
                    }
                }
            }
            
            System.out.println("✓ Generated attendance_sample.csv successfully!");
            System.out.println("File contains attendance records for " + numStudents + " students over " + numDays + " days.");
            
        } catch (IOException e) {
            System.err.println("Error writing CSV file: " + e.getMessage());
            e.printStackTrace();
        }
    }
}
