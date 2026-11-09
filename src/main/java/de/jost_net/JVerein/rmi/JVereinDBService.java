/**********************************************************************
 * Kopie aus Hibiscus
 * Copyright (c) by willuhn software & services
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

import java.rmi.RemoteException;
import java.sql.Connection;

import de.willuhn.datasource.rmi.DBService;
import de.willuhn.jameica.system.Settings;
import de.willuhn.util.ApplicationException;

/**
 * Interface fuer den Datenbank-Service von JVerein.
 */
public interface JVereinDBService extends DBService
{
  /**
   * Einstellungen fuer die DB-Services.
   */
  public final static Settings SETTINGS = new Settings(JVereinDBService.class);

  /**
   * Setze einen neuen Treiber, nur möglich, wenn nicht gestartet
   * 
   * @param driver
   * @throws RemoteException
   */
  public void setDriver(DBSupport driver) throws RemoteException;

  /**
   * Installiert und updated die Datenbank.
   * 
   * @throws RemoteException
   *           Wenn es beim Update der Datenbank zu einem Fehler kam.
   * @throws ApplicationException
   */
  public void update() throws RemoteException, ApplicationException;

  public Connection getConnection() throws RemoteException;

  /**
   * Fuehrt ein SQL-Update-Statement aus und gibt die anzahl geänderter Zeilen
   * zurück. Für Updates und Inserts, also alle Queries die keine Abfragen sind.
   * 
   * @param sql
   *          das Statement.
   * @param params
   *          die Parameter zur Erzeugung des PreparedStatements.
   * @return die anzahl geänderter Zeilen.
   * @throws RemoteException
   */
  public int executeUpdate(String sql, Object[] params) throws RemoteException;

  /**
<<<<<<< Upstream, based on 2c9eafcb892196a386147ac748d62eb01e3f1449
   * Liefert den verwendeten Treiber.
   * 
   * @return der Treiber.
   * @throws RemoteException
=======
   * Liefert den ClassName des aktuellen Treibers
   * 
   * @return
>>>>>>> 1c343d1 Weiter umgestellt
   */
  public DBSupport getDriver() throws RemoteException;
}
