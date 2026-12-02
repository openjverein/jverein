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
import de.willuhn.jameica.plugin.Version;
import de.willuhn.jameica.system.Application;
import de.willuhn.logging.Logger;
import de.willuhn.util.ApplicationException;
import de.willuhn.util.ProgressMonitor;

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
    // TODO sollte bei noch nicht existierender DB und unterstützung von Jameica
    // H2v2 sein, als default
    this(
        SETTINGS.getString("database.driver", DBSupportH2Impl.class.getName()));
  }

  /**
   * Konstruktor mit expliziter Angabe des Treibers.
   * 
   * @param driverClass
   *          der zu verwendende Treiber.
   * @throws RemoteException
   */
  protected JVereinDBServiceImpl(String driverClass) throws RemoteException
  {
    super();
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

  public void setDriver(String driver) throws RemoteException
  {
    if (isStarted())
    {
      throw new RemoteException(
          "Server läuft, es kann kein neuer Treiber gesetzt werden");
    }
    if (driver == null)
      throw new RemoteException("no driver given");
    Logger.info("loading database driver: " + driver);
    try
    {
      Class<?> c = Application.getClassLoader().load(driver);
      this.driver = (DBSupport) c.getConstructor().newInstance();
    }
    catch (Throwable t)
    {
      throw new RemoteException("unable to load database driver " + driver, t);
    }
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
  public void checkConsistency() throws RemoteException, ApplicationException
  {
    this.driver.checkConsistency(getConnection());
  }

  @Override
  public void install() throws RemoteException
  {
    ProgressMonitor monitor = Application.getCallback().getStartupMonitor();
    monitor.setStatusText("Installiere JVerein");
  }

  @Override
  public void update(Version oldVersion, Version newVersion)
  {
    //
  }

  // TODO Überschrieben um es public zu machen. Wird für Migration gebraucht
  // Evtl. Sollte die Migration auch in dieser Klasse gestartet werden
  @Override
  public Connection getConnection() throws RemoteException
  {
    return super.getConnection();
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
  public String getSQLTimestamp(String content) throws RemoteException
  {
    return this.driver.getSQLTimestamp(content);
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

  @Override
  public DBSupport getDriver() throws RemoteException
  {
    return driver;
  }

}
