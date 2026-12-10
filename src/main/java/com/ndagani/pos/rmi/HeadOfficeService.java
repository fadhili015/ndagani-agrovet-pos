package com.ndagani.pos.rmi;

import com.ndagani.pos.model.SyncResult;

import java.math.BigDecimal;
import java.rmi.Remote;
import java.rmi.RemoteException;
import java.util.Map;

/**
 * Public RMI interface exposed by the Ndagani head-office service.
 *
 * <p>The head office (Chuka Town) and the shop (Ndagani Market) communicate
 * over this interface. The JavaFX POS client polls it for the latest
 * published prices; the Swing back office calls {@link #synchronize} to push
 * price changes and pull back the daily sales total and a stock snapshot.</p>
 *
 * <p>All methods are declared to throw {@link RemoteException} as required by
 * RMI, and every parameter and return value is {@link java.io.Serializable}
 * (BigDecimal, Map of Integer-&gt;BigDecimal/Integer, String, boolean,
 * SyncResult).</p>
 *
 * <p>The service binds into the RMI registry under the name
 * {@code NdaganiHeadOffice}; see {@code RmiServerMain}.</p>
 *
 * @author Ndagani Agrovet Development Team
 */
public interface HeadOfficeService extends Remote {

    /** Registry name under which the service is bound. */
    String SERVICE_NAME = "NdaganiHeadOffice";

    /** Default RMI registry port. */
    int DEFAULT_PORT = 1099;

    /**
     * Health check / synchronisation status probe.
     *
     * @return a short status string such as
     *         {@code "Ndagani head-office service OK @ 2026-12-07T14:32"}
     * @throws RemoteException on communication failure
     */
    String ping() throws RemoteException;

    /**
     * Retrieves the current unit price of every product (a PULL of prices).
     *
     * @return product id -&gt; unit price
     * @throws RemoteException on communication or database failure
     */
    Map<Integer, BigDecimal> currentPrices() throws RemoteException;

    /**
     * Publishes (pushes) a new unit price for one product from head office.
     *
     * <p>The price is written to the {@code products} table and a
     * synchronisation row is logged. JavaFX clients see the new price on
     * their next {@link #currentPrices} poll.</p>
     *
     * @param productId the product whose price is changing
     * @param newPrice  the new unit price
     * @return {@code true} if a product row was updated
     * @throws RemoteException on communication or database failure
     */
    boolean publishPrice(int productId, BigDecimal newPrice) throws RemoteException;

    /**
     * Retrieves the shop's daily sales total (the sum of today's
     * {@code sales.total_amount}).
     *
     * @return today's total, or zero if no sales yet
     * @throws RemoteException on communication or database failure
     */
    BigDecimal dailySalesTotal() throws RemoteException;

    /**
     * Retrieves a stock snapshot - the on-hand quantity of every product.
     *
     * @return product id -&gt; quantity on hand
     * @throws RemoteException on communication or database failure
     */
    Map<Integer, Integer> stockSnapshot() throws RemoteException;

    /**
     * One-call synchronisation: optionally pushes price updates from the
     * client, then returns the daily sales total, the latest prices and the
     * stock snapshot together with a status message.
     *
     * <p>This is the method the Swing back office calls from its
     * "Synchronization" menu. The result's {@code statusMessage} and
     * {@code success} flag are also written to the {@code sync_log} table
     * (receiving/sending synchronisation status).</p>
     *
     * @param client      the calling client, e.g. {@code "SWING-BACKOFFICE"}
     * @param pricePushes product id -&gt; new price to publish, or
     *                    {@code null}/empty to skip the push and only pull
     * @return a {@link SyncResult} bundling daily total, prices, stock and
     *         status
     * @throws RemoteException on communication or database failure
     */
    SyncResult synchronize(String client, Map<Integer, BigDecimal> pricePushes)
            throws RemoteException;
}
