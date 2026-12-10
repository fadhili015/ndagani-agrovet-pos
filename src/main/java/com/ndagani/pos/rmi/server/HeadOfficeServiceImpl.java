package com.ndagani.pos.rmi.server;

import com.ndagani.pos.dao.ProductDao;
import com.ndagani.pos.dao.SaleDao;
import com.ndagani.pos.dao.StockDao;
import com.ndagani.pos.dao.SyncLogDao;
import com.ndagani.pos.model.Product;
import com.ndagani.pos.model.SyncResult;
import com.ndagani.pos.rmi.HeadOfficeService;

import java.math.BigDecimal;
import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Server-side implementation of {@link HeadOfficeService}.
 *
 * <p>Extends {@link UnicastRemoteObject} so the instance is automatically
 * exported and a stub can be bound into the RMI registry. Every method
 * delegates to a JDBC DAO and wraps {@link SQLException} in
 * {@link RemoteException} so clients see a single error type.</p>
 *
 * <p>All state is in the MySQL database; the server itself is stateless
 * apart from the DAO instances, so it can be restarted safely.</p>
 *
 * @author Ndagani Agrovet Development Team
 */
public class HeadOfficeServiceImpl extends UnicastRemoteObject
        implements HeadOfficeService {

    private static final long serialVersionUID = 1L;

    private final ProductDao productDao = new ProductDao();
    private final StockDao stockDao = new StockDao();
    private final SaleDao saleDao = new SaleDao();
    private final SyncLogDao syncLogDao = new SyncLogDao();

    /** Required because the parent declares a constructor that throws RemoteException. */
    public HeadOfficeServiceImpl() throws RemoteException {
        super();
    }

    @Override
    public String ping() throws RemoteException {
        return "Ndagani head-office service OK @ "
             + LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
    }

    @Override
    public Map<Integer, BigDecimal> currentPrices() throws RemoteException {
        try {
            Map<Integer, BigDecimal> prices = new HashMap<>();
            for (Product p : productDao.findAll()) {
                prices.put(p.getId(), p.getUnitPrice());
            }
            return prices;
        } catch (SQLException e) {
            throw new RemoteException("currentPrices failed", e);
        }
    }

    @Override
    public boolean publishPrice(int productId, BigDecimal newPrice) throws RemoteException {
        try {
            boolean ok = productDao.updatePrice(productId, newPrice);
            syncLogDao.insert(
                "HEAD-OFFICE",
                "PUSH",
                "Price update for product " + productId + " -> KSh " + newPrice,
                ok ? "SUCCESS" : "FAILED");
            return ok;
        } catch (SQLException e) {
            throw new RemoteException("publishPrice failed", e);
        }
    }

    @Override
    public BigDecimal dailySalesTotal() throws RemoteException {
        try {
            return saleDao.dailyTotal(null);   // today
        } catch (SQLException e) {
            throw new RemoteException("dailySalesTotal failed", e);
        }
    }

    @Override
    public Map<Integer, Integer> stockSnapshot() throws RemoteException {
        try {
            Map<Integer, Integer> snap = new HashMap<>();
            for (var row : stockDao.findAllWithProduct()) {
                snap.put(row.getProductId(), row.getQuantityOnHand());
            }
            return snap;
        } catch (SQLException e) {
            throw new RemoteException("stockSnapshot failed", e);
        }
    }

    @Override
    public SyncResult synchronize(String client, Map<Integer, BigDecimal> pricePushes)
            throws RemoteException {
        boolean success = true;
        String status;
        int pushed = 0;
        try {
            // PUSH: apply any price updates from the client.
            if (pricePushes != null && !pricePushes.isEmpty()) {
                for (var e : pricePushes.entrySet()) {
                    if (productDao.updatePrice(e.getKey(), e.getValue())) {
                        pushed++;
                    }
                }
            }
            // PULL: gather current prices, stock and the daily total.
            Map<Integer, BigDecimal> prices = currentPrices();
            Map<Integer, Integer> stock = stockSnapshot();
            BigDecimal daily = saleDao.dailyTotal(null);

            status = String.format(
                "Synchronised: %d price(s) pushed, %d prices and %d stock rows returned, "
              + "daily total KSh %s.",
                pushed, prices.size(), stock.size(), daily.toPlainString());

            syncLogDao.insert(client == null ? "UNKNOWN" : client,
                              "PUSH+PULL", status, "SUCCESS");
            return new SyncResult(true, status,
                LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
                daily, prices, stock);
        } catch (SQLException e) {
            success = false;
            status = "Synchronisation failed: " + e.getMessage();
            try {
                syncLogDao.insert(client == null ? "UNKNOWN" : client,
                                  "PUSH+PULL", status, "FAILED");
            } catch (SQLException ignore) {
                // best-effort logging
            }
            throw new RemoteException(status, e);
        }
    }
}
