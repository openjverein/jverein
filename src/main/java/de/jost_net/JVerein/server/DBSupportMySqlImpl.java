/**********************************************************************
 * Copyright (c) by Michael Trapp
 * This program is free software: you can redistribute it and/or modify it under the terms of the 
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the 
 * License, or (at your option) any later version.
 *
 *  This program is distributed in the hope that it will be useful,  but WITHOUT ANY WARRANTY; without 
 *  even the implied warranty of  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See 
 *  the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License along with this program.  If not, 
 * see <http://www.gnu.org/licenses/>.
 * 
 * heiner@jverein.de
 * www.jverein.de
 **********************************************************************/
package de.jost_net.JVerein.server;

import java.net.URI;
import java.rmi.RemoteException;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import de.jost_net.JVerein.rmi.DBSupport;
import de.jost_net.JVerein.rmi.JVereinDBService;
import de.willuhn.jameica.system.Application;
import de.willuhn.logging.Logger;
import de.willuhn.util.ApplicationException;

/**
 * Implementierung des Datenbank-Supports fuer MySQL.
 */
public class DBSupportMySqlImpl extends DBSupport
{

  private static final long serialVersionUID = 3516299482096025540L;

  private final static String DRIVER_MARIADB = "org.mariadb.jdbc.Driver";

  private final static String DRIVER_MYSQL = "com.mysql.cj.jdbc.Driver";

  private final static String DRIVER_MYSQL_OLD = "com.mysql.jdbc.Driver";

  private String jdbcScheme = "jdbc:mysql";

  private String jdbcParameters = "?useUnicode=Yes&characterEncoding=ISO8859_1";

  public DBSupportMySqlImpl()
  {
    String url = JVereinDBService.SETTINGS.getString(
        "database.driver.mysql.jdbcurl",
        "jdbc:mysql://localhost:3306/jverein?useUnicode=Yes&characterEncoding=ISO8859_1");

    parseJdbcUrl(url);

    setJdbcBenutzer(JVereinDBService.SETTINGS
        .getString("database.driver.mysql.username", "jverein"));

    setJdbcPasswort(JVereinDBService.SETTINGS
        .getString("database.driver.mysql.password", ""));
  }

  /**
   * @see de.willuhn.jameica.hbci.rmi.DBSupport#getJdbcDriver()
   */
  @Override
  public String getJdbcDriver()
  {
    // Checken, ob explizit ein Treiber angegeben ist:
    String s = JVereinDBService.SETTINGS
        .getString("database.driver.mysql.jdbcdriver", null);
    if (s != null && s.length() > 0)
    {
      Logger.info("using user-configured JDBC driver: " + s);
      return s;
    }

    Logger.info("try to determine JDBC driver");

    // Wir versuchen, den passenden Treiber automatisch zu ermitteln.
    final String url = this.getJdbcUrl();
    String driver = null;
    if (url.startsWith("jdbc:mariadb"))
    {
      driver = DRIVER_MARIADB;
    }
    else
    {
      // Checken, welchen von beiden Treibern wir haben
      try
      {
        // Können wir den neuen laden?
        Class.forName(DRIVER_MYSQL);
        driver = DRIVER_MYSQL;
      }
      catch (Throwable t)
      {
        // OK, dann den alten Treiber
        driver = DRIVER_MYSQL_OLD;
      }
    }

    Logger.info("auto-detected JDBC driver: " + driver);
    return driver;
  }

  /**
   * @see de.willuhn.jameica.hbci.rmi.DBSupport#getJdbcUrl()
   */
  @Override
  public String getJdbcUrl()
  {
    return jdbcScheme + "://" + getServer() + ":" + getJdbcPort() + "/"
        + getJdbcDatenbank() + jdbcParameters;
  }

  @Override
  public void saveSettings()
  {
    JVereinDBService.SETTINGS.setAttribute("database.driver.mysql.jdbcurl",
        getJdbcUrl());

    JVereinDBService.SETTINGS.setAttribute("database.driver.mysql.username",
        getJdbcUsername());

    JVereinDBService.SETTINGS.setAttribute("database.driver.mysql.password",
        getJdbcPassword());
  }

  public void parseJdbcUrl(String jdbcUrl)
  {
    try
    {
      if (jdbcUrl == null || !jdbcUrl.startsWith("jdbc:"))
        throw new IllegalArgumentException("Ungültige JDBC-URL");

      String url = jdbcUrl.substring("jdbc:".length());

      URI uri = new URI(url);

      if (!"mysql".equals(uri.getScheme())
          && !"mariadb".equals(uri.getScheme()))
        throw new IllegalArgumentException("Unbekanntes JDBC-Schema");

      jdbcScheme = "jdbc:" + uri.getScheme();

      setJdbcServer(uri.getHost());

      int port = uri.getPort();
      setJdbcPort(port > 0 ? String.valueOf(port) : "3306");

      String path = uri.getPath();
      if (path != null && path.startsWith("/"))
        path = path.substring(1);

      setJdbcDatenbank(path);

      String query = uri.getRawQuery();
      jdbcParameters = query != null ? "?" + query : "";
    }
    catch (Exception e)
    {
      throw new IllegalArgumentException(
          "Ungültige MySQL/MariaDB-JDBC-URL: " + jdbcUrl, e);
    }
  }

  @Override
  public void checkConsistency(Connection conn) throws ApplicationException
  {
    if (!Application.inClientMode())
    {
      try
      {
        new JVereinUpdateProvider(this, conn,
            Application.getCallback().getStartupMonitor());
      }
      catch (Exception e2)
      {
        Logger.error("Datenbankupdate kann nicht ausgeführt werden.", e2);
        throw new ApplicationException(e2.getMessage(), e2);
      }
    }
  }

  /**
   * @see de.willuhn.jameica.hbci.rmi.DBSupport#getInsertWithID()
   */
  @Override
  public boolean getInsertWithID()
  {
    return false;
  }

  private long lastCheck = 0;

  /**
   * @see de.willuhn.jameica.hbci.rmi.DBSupport#checkConnection(java.sql.Connection)
   */
  @Override
  public void checkConnection(Connection conn) throws RemoteException
  {
    long newCheck = System.currentTimeMillis();
    if ((newCheck - lastCheck) < (10 * 1000L))
      return; // Wir checken hoechstens aller 10 Sekunden

    Statement s = null;
    ResultSet rs = null;
    try
    {
      s = conn.createStatement();
      rs = s.executeQuery("select 1");
      lastCheck = newCheck;
    }
    catch (SQLException e)
    {
      // das Ding liefert in getMessage() den kompletten Stacktrace mit, den
      // brauchen wir
      // nicht (das muellt uns nur das Log voll) Also fangen wir sie und werden
      // eine neue
      // saubere mit kurzem Fehlertext
      String msg = e.getMessage();
      if (msg != null && msg.indexOf("\n") != -1)
        msg = msg.substring(0, msg.indexOf("\n"));
      throw new RemoteException(msg);
    }
    finally
    {
      try
      {
        if (rs != null)
          rs.close();
        if (s != null)
          s.close();
      }
      catch (Exception e)
      {
        throw new RemoteException("unable to close statement/resultset", e);
      }
    }
  }

  @Override
  public int getTransactionIsolationLevel()
  {
    // damit sehen wir Datenbank-Updates durch andere
    // ohne vorher ein COMMIT machen zu muessen
    // Insbesondere bei MySQL sinnvoll.
    return Connection.TRANSACTION_READ_COMMITTED;
  }
}
