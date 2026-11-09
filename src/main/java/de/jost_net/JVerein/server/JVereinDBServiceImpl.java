/**********************************************************************
 * Copyright (c) by Heiner Jostkleigrewe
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

import java.rmi.RemoteException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;

import de.jost_net.JVerein.rmi.DBSupport;
import de.jost_net.JVerein.rmi.JVereinDBService;
import de.willuhn.datasource.db.DBServiceImpl;
import de.willuhn.jameica.system.Application;
import de.willuhn.logging.Logger;
import de.willuhn.util.ApplicationException;

public class JVereinDBServiceImpl extends DBServiceImpl
    implements JVereinDBService
{

  private static final long serialVersionUID = 7221618925760171630L;

  private DBSupport driver = null;

  /**
   * @throws RemoteException
   */
  public JVereinDBServiceImpl() throws RemoteException
  {
    super();

    // TODO sollte bei noch nicht existierender DB und unterstützung von Jameica
    // H2v2 sein, als default
    String driverClass = SETTINGS.getString("database.driver",
        DBSupportH2Impl.class.getName());

    this.setClassloader(Application.getClassLoader());
    this.setClassFinder(Application.getClassLoader().getClassFinder());
    if (driverClass == null)
      throw new RemoteException("no driver given");
    Logger.info("loading database driver: " + driverClass);
    try
    {
      Class<?> c = Application.getClassLoader().load(driverClass);
      this.driver = (DBSupport) c.getConstructor().newInstance();
    }
    catch (Throwable t)
    {
      throw new RemoteException("unable to load database driver " + driverClass,
          t);
    }
  }

  /**
   * Konstruktor mit expliziter Angabe des Treibers.
   * 
   * @param driverClass
   *          der zu verwendende Treiber.
   * @throws RemoteException
   */
  public JVereinDBServiceImpl(DBSupport driver) throws RemoteException
  {
    super();

    if (driver == null)
      throw new RemoteException("no driver given");

    this.setClassloader(Application.getClassLoader());
    this.setClassFinder(Application.getClassLoader().getClassFinder());

    this.driver = driver;
  }

  @Override
  public void setDriver(DBSupport driver) throws RemoteException
  {
    if (isStarted())
    {
      throw new RemoteException(
          "Server läuft, es kann kein neuer Treiber gesetzt werden");
    }
    if (driver == null)
      throw new RemoteException("no driver given");
    Logger.info("loading database driver: " + driver);

    this.driver = driver;
  }

  @Override
  public String getName()
  {
    return "Datenbank-Service für JVerein";
  }

  @Override
  protected boolean getAutoCommit() throws RemoteException
  {
    return SETTINGS.getBoolean("autocommit", super.getAutoCommit());
  }

  /**
   * @see de.willuhn.datasource.db.DBServiceImpl#getTransactionIsolationLevel()
   */
  @Override
  protected int getTransactionIsolationLevel() throws RemoteException
  {
    return this.driver.getTransactionIsolationLevel();
  }

  @Override
  protected String getJdbcDriver()
  {
    return this.driver.getJdbcDriver();
  }

  @Override
  protected String getJdbcPassword()
  {
    return this.driver.getJdbcPassword();
  }

  @Override
  protected String getJdbcUrl()
  {
    return this.driver.getJdbcUrl();
  }

  @Override
  protected String getJdbcUsername()
  {
    return this.driver.getJdbcUsername();
  }

  @Override
  public void update() throws RemoteException, ApplicationException
  {
    this.driver.update(getConnection());
  }

  // Überschrieben um es public zu machen. Wird für Migration gebraucht
  @Override
  public Connection getConnection() throws RemoteException
  {
    return super.getConnection();
  }

  @Override
  public synchronized void start() throws RemoteException
  {
    System.setProperty(JVereinDBServiceImpl.class.getName() + ".uppercase",
        driver.useUppercase() ? "true" : "false");

    super.start();
  }

  @Override
  public DBSupport getDriver()
  {
    return driver;
  }

  @Override
  public int executeUpdate(String sql, Object[] params) throws RemoteException
  {
    PreparedStatement ps = null;
    ResultSet rs = null;
    try
    {
      ps = getConnection().prepareStatement(sql);
      if (params != null)
      {
        for (int i = 0; i < params.length; ++i)
        {
          Object o = params[i];
          if (o == null)
            ps.setNull((i + 1), Types.NULL);
          else
            ps.setObject((i + 1), params[i]);
        }
      }
      return ps.executeUpdate();
    }
    catch (SQLException e)
    {
      Logger.error("error while executing sql statement", e);
      throw new RemoteException(
          "error while executing sql statement: " + e.getMessage(), e);
    }
    finally
    {
      if (rs != null)
      {
        try
        {
          rs.close();
        }
        catch (Throwable t)
        {
          Logger.error("error while closing resultset", t);
        }
      }
      if (ps != null)
      {
        try
        {
          ps.close();
        }
        catch (Throwable t2)
        {
          Logger.error("error while closing statement", t2);
        }
      }
    }
  }

  @Override
  protected boolean getInsertWithID() throws RemoteException
  {
    return this.driver.getInsertWithID();
  }

  @Override
  protected void checkConnection(Connection conn) throws SQLException
  {
    try
    {
      this.driver.checkConnection(conn);
    }
    catch (RemoteException re)
    {
      throw new SQLException(re.getMessage());
    }
    super.checkConnection(conn);
  }

}
