/**********************************************************************
 * Kopie aus Hibiscus
 * Copyright (c) by willuhn software & services
 * 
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

package de.jost_net.JVerein.rmi;

import java.io.File;
import java.io.FileReader;
import java.io.Serializable;
import java.rmi.RemoteException;
import java.sql.Connection;
import java.util.Objects;

import de.jost_net.JVerein.server.JVereinUpdateProvider;
import de.willuhn.jameica.system.Application;
import de.willuhn.logging.Logger;
import de.willuhn.sql.ScriptExecutor;
import de.willuhn.util.ApplicationException;

/**
 * Abstract Class fuer eine unterstuetzte Datenbank. Fuer den Suppoert einer
 * neuen Datenbank (z.Bsp. MySQL) in OpenJVerein muss diese Klasse erweiter
 * werden.
 */
public abstract class DBSupport implements Serializable
{

  private static final long serialVersionUID = 8344265686929785808L;

  private String server;

  private String port;

  private String datenbank;

  private String benutzer;

  private String passwort;

  /**
   * Prueft die Datenbankverbindung.
   * 
   * @param conn
   *          die Datenbank-Connection.
   * @throws RemoteException
   *           Wenn die Verbindung defekt ist und vom DB-Service neu erzeugt
   *           werden muss.
   */
  public abstract void checkConnection(Connection conn) throws RemoteException;

  /**
   * Checkt die Konsistenz der Datenbank.
   * 
   * @param conn
   *          die Datenbank-Connection.
   * @throws RemoteException
   *           Wenn es beim Pruefen der Datenbank-Konsistenz zu einem Fehler
   *           kam.
   * @throws ApplicationException
   *           wenn die Datenbank-Konsistenz nicht gewaehrleistet ist.
   */
  public void update(Connection conn)
      throws RemoteException, ApplicationException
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
   * Fuehrt ein SQL-Update-Script auf der Datenbank aus.
   * 
   * @param conn
   *          die Datenbank-Connection.
   * @param sqlScript
   *          das SQL-Script.
   * @throws RemoteException
   */
  public void execute(Connection conn, File sqlScript) throws RemoteException
  {
    if (sqlScript == null)
      return;

    if (!sqlScript.canRead() || !sqlScript.exists())
      return;

    Logger.info("executing sql script: " + sqlScript.getAbsolutePath());

    FileReader reader = null;

    try
    {
      reader = new FileReader(sqlScript);
      ScriptExecutor.execute(reader, conn);
    }
    catch (RemoteException re)
    {
      throw re;
    }
    catch (Exception e)
    {
      throw new RemoteException("error while executing sql script " + sqlScript,
          e);
    }
    finally
    {
      try
      {
        if (reader != null)
          reader.close();
      }
      catch (Exception e3)
      {
        Logger.error("error while closing file " + sqlScript, e3);
      }
    }
  }

  /**
   * Legt fest, ob SQL-Insert-Queries mit oder ohne ID erzeugt werden sollen.
   * 
   * @return true, wenn die Insert-Queries mit ID erzeugt werden.
   * @throws RemoteException
   *           Siehe auch:
   *           de.willuhn.datasource.db.DBServiceImpl#getInsertWithID()
   */
  public boolean getInsertWithID() throws RemoteException
  {
    return false;
  }

  public String getJdbcDatenbank()
  {
    return datenbank == null ? "" : datenbank;
  }

  /**
   * Liefert den Klassennamen des JDBC-Treibers.
   * 
   * @return der JDBC-Treiber.
   */
  public abstract String getJdbcDriver();

  /**
   * Liefert das Passwort des Datenbank-Users.
   * 
   * @return das Passwort.
   */
  public String getJdbcPassword()
  {
    return passwort == null ? "" : passwort;
  }

  public String getJdbcPort()
  {
    return port == null ? "" : port;
  }

  /**
   * Liefert die JDBC-URL.
   * 
   * @return die JDBC-URL.
   */
  public abstract String getJdbcUrl();

  /**
   * Liefert den Usernamen des Datenbank-Users.
   * 
   * @return Username.
   */
  public String getJdbcUsername()
  {
    return benutzer == null ? "" : benutzer;
  }

  public String getServer()
  {
    return server == null ? "" : server;
  }

  /**
   * Liefert das Transaction-Isolation-Level.
   * 
   * @see de.willuhn.datasource.db.DBServiceImpl#getTransactionIsolationLevel()
   */
  public int getTransactionIsolationLevel()
  {
    return -1;
  }

  public abstract void saveSettings();

  public void setJdbcBenutzer(String benutzer)
  {
    this.benutzer = benutzer;
  }

  public void setJdbcDatenbank(String datenbank)
  {
    this.datenbank = datenbank;
  }

  public void setJdbcPasswort(String passwort)
  {
    this.passwort = passwort;
  }

  public void setJdbcPort(String port)
  {
    this.port = port;
  }

  public void setJdbcServer(String server)
  {
    this.server = server;
  }

  public boolean isSameDatabase(DBSupport other)
  {
    if (other == null || getClass() != other.getClass())
      return false;

    return Objects.equals(getJdbcUrl(), other.getJdbcUrl())
        && Objects.equals(getJdbcUsername(), other.getJdbcUsername());

  }

  public boolean useUppercase()
  {
    return false;
  }
}
