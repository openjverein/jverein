/**********************************************************************
 * Kopie aus Hibiscus
 * Copyright (c) by willuhn software & services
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

import java.sql.Connection;

import de.jost_net.JVerein.JVereinPlugin;
import de.jost_net.JVerein.rmi.DBSupport;
import de.jost_net.JVerein.rmi.JVereinDBService;
import de.willuhn.jameica.system.Application;

/**
 * Implementierung des Datenbank-Supports fuer H2-Database
 * (http://www.h2database.com).
 */
public class DBSupportH2Impl extends DBSupport
{

  private static final long serialVersionUID = 8429636916402991936L;

  public DBSupportH2Impl()
  {
    setJdbcBenutzer(JVereinDBService.SETTINGS
        .getString("database.driver.h2.username", "jverein"));

    setJdbcPasswort(JVereinDBService.SETTINGS
        .getString("database.driver.h2.password", "jverein"));

    setJdbcDatenbank("jverein");
  }

  @Override
  public String getJdbcDriver()
  {
    return "org.h2.Driver";
  }

  @Override
  public String getJdbcUrl()
  {
    String url = "jdbc:h2:" + Application.getPluginLoader()
        .getPlugin(JVereinPlugin.class).getResources().getWorkPath() + "/h2db/"
        + getJdbcDatenbank();

    if (JVereinDBService.SETTINGS.getBoolean("database.driver.h2.auto_server",
        false))
    {
      url += ";AUTO_SERVER=TRUE";
    }
    return url;
  }

  @Override
  public void saveSettings()
  {
    JVereinDBService.SETTINGS.setAttribute("database.driver.h2.username",
        getJdbcUsername());

    JVereinDBService.SETTINGS.setAttribute("database.driver.h2.password",
        getJdbcPassword());
  }

  /**
   * @see de.willuhn.jameica.hbci.rmi.DBSupport#checkConnection(java.sql.Connection)
   */
  @Override
  public void checkConnection(Connection conn)
  {
    // brauchen wir bei H2 nicht, da Embedded
  }

  @Override
  public boolean useUppercase()
  {
    return true;
  }
}
