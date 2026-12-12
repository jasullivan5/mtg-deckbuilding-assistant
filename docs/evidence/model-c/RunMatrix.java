import dev.mtg.assistant.Catalog;
import dev.mtg.assistant.MainKt;
import kotlin.Unit;

// Launch with JDK 25 in source-file mode. Each pair invokes the installed CLI entry point.
class RunMatrix {
    public static void main(String[] args) {
        if (args.length == 0 || args.length % 2 != 0) {
            throw new IllegalArgumentException("Supply request/output path pairs.");
        }
        long startup = System.nanoTime();
        var catalog = new Catalog();
        System.out.printf("Shared catalog load %.3f s%n", secondsSince(startup));

        for (int index = 0; index < args.length; index += 2) {
            String[] command = {
                "research", "native-gameplay", "--request", args[index], "--output", args[index + 1]
            };
            long started = System.nanoTime();
            int status = MainKt.runCli(command, () -> catalog, message -> {
                System.out.println(message);
                return Unit.INSTANCE;
            }, message -> {
                System.err.println(message);
                return Unit.INSTANCE;
            });
            if (status != 0) System.exit(status);
            System.out.printf("%s elapsed %.3f s%n", args[index + 1], secondsSince(started));
        }
    }

    private static double secondsSince(long start) {
        return (System.nanoTime() - start) / 1_000_000_000.0;
    }
}
