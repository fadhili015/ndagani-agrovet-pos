package com.ndagani.pos.rmi.client;

import com.ndagani.pos.rmi.HeadOfficeService;

import java.rmi.NotBoundException;
import java.rmi.RemoteException;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;

/**
 * Helper for locating the {@link HeadOfficeService} stub in the RMI registry.
 *
 * <p>Both the JavaFX POS client (which polls for published prices) and the
 * Swing back office (which calls {@link HeadOfficeService#synchronize}) use
 * this class to obtain the remote reference.</p>
 *
 * @author Ndagani Agrovet Development Team
 */
public final class RmiClient {

    /** Default host - everything runs on the same computer for the demo. */
    public static final String DEFAULT_HOST = "localhost";

    private RmiClient() { }

    /**
     * Looks up the head-office service.
     *
     * @param host the registry host ({@code null} -&gt; {@link #DEFAULT_HOST})
     * @param port the registry port ({@code &lt;= 0} -&gt; {@link HeadOfficeService#DEFAULT_PORT})
     * @return the remote service
     * @throws RemoteException   on communication failure
     * @throws NotBoundException if the service is not registered
     */
    public static HeadOfficeService lookup(String host, int port)
            throws RemoteException, NotBoundException {
        String h = (host == null || host.isBlank()) ? DEFAULT_HOST : host;
        int p = (port <= 0) ? HeadOfficeService.DEFAULT_PORT : port;
        Registry registry = LocateRegistry.getRegistry(h, p);
        return (HeadOfficeService) registry.lookup(HeadOfficeService.SERVICE_NAME);
    }

    /**
     * Convenience lookup using the default host and port.
     *
     * @return the remote service
     * @throws RemoteException   on communication failure
     * @throws NotBoundException if the service is not registered
     */
    public static HeadOfficeService lookup() throws RemoteException, NotBoundException {
        return lookup(DEFAULT_HOST, HeadOfficeService.DEFAULT_PORT);
    }

    /**
     * Tries to connect and ping; returns a status string for display.
     *
     * @return the ping reply, or an error message
     */
    public static String tryPing() {
        try {
            return lookup().ping();
        } catch (Exception e) {
            return "Cannot reach RMI server: " + e.getMessage()
                 + " (start com.ndagani.pos.rmi.server.RmiServerMain first)";
        }
    }
}
