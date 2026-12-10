package com.ndagani.pos.rmi.server;

import com.ndagani.pos.rmi.HeadOfficeService;
import com.ndagani.pos.util.DatabaseConnection;

import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;

/**
 * Entry point that starts the RMI registry and binds the
 * {@link HeadOfficeService} stub.
 *
 * <p>Run with:</p>
 * <pre>
 *   mvn exec:java -Dexec.mainClass=com.ndagani.pos.rmi.server.RmiServerMain
 * </pre>
 * <p>or, after packaging:</p>
 * <pre>
 *   java -cp target/ndagani-pos-1.0.0.jar com.ndagani.pos.rmi.server.RmiServerMain
 * </pre>
 *
 * <p>The server, the JavaFX client and the Swing back office are intended to
 * run on the same computer, so the default host is {@code localhost} and the
 * default port is {@link HeadOfficeService#DEFAULT_PORT} (1099). Pass a port
 * as the first argument to override it.</p>
 *
 * @author Ndagani Agrovet Development Team
 */
public final class RmiServerMain {

    private RmiServerMain() { }

    public static void main(String[] args) {
        int port = HeadOfficeService.DEFAULT_PORT;
        if (args.length > 0) {
            try {
                port = Integer.parseInt(args[0]);
            } catch (NumberFormatException e) {
                System.err.println("Invalid port '" + args[0]
                    + "', using default " + port);
            }
        }

        try {
            // Quick DB sanity check so start-up failures are obvious.
            System.out.println("[RMI] " + DatabaseConnection.ping());

            // Create (or reuse) the RMI registry on the chosen port.
            Registry registry;
            try {
                registry = LocateRegistry.createRegistry(port);
                System.out.println("[RMI] Created registry on port " + port);
            } catch (Exception alreadyRunning) {
                registry = LocateRegistry.getRegistry(port);
                System.out.println("[RMI] Reusing existing registry on port " + port);
            }

            HeadOfficeService service = new HeadOfficeServiceImpl();
            registry.rebind(HeadOfficeService.SERVICE_NAME, service);
            System.out.println("[RMI] Bound '" + HeadOfficeService.SERVICE_NAME
                + "' -> " + service.getClass().getSimpleName());
            System.out.println("[RMI] " + service.ping());
            System.out.println("[RMI] Head-office service ready. Press Enter to stop.");

            // Block so the JVM stays alive serving clients. The exported
            // object keeps non-daemon threads, but reading stdin gives the
            // demonstrator a clean way to stop.
            System.in.read();
            System.out.println("[RMI] Shutting down.");
        } catch (Exception e) {
            System.err.println("[RMI] Failed to start: " + e.getMessage());
            e.printStackTrace();
            System.exit(1);
        }
    }
}
