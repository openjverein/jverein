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

package de.jost_net.JVerein.DBTools;

import java.rmi.RemoteException;
import java.util.ArrayList;
import java.util.List;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.rmi.Version;
import de.willuhn.datasource.rmi.DBObject;
import de.willuhn.logging.Logger;
import de.willuhn.util.ApplicationException;

public class DBTransaction
{
  private static DBObject transactionObjekt;

  private static final List<Runnable> afterCommit = new ArrayList<>();

  private static final List<Runnable> afterRollback = new ArrayList<>();

  public static synchronized void starten() throws ApplicationException
  {
    if (transactionObjekt != null)
    {
      Logger.info("Datenbank Transaktion läuft bereits");
      return;
    }
    try
    {
      if (transactionObjekt == null)
      {
        transactionObjekt = Einstellungen.getDBService()
            .createObject(Version.class, null);
      }

      transactionObjekt.transactionBegin();

      afterCommit.clear();
      afterRollback.clear();
    }
    catch (RemoteException ex)
    {
      throw new ApplicationException(
          "Datenbank Transaktion kann nicht gestartet werden!", ex);
    }
  }

  public static void afterCommit(Runnable action)
  {
    if (transactionObjekt == null)
    {
      throw new IllegalStateException("Keine aktive Datenbanktransaktion");
    }
    afterCommit.add(action);
  }

  public static void afterRollback(Runnable action)
  {
    if (transactionObjekt == null)
    {
      throw new IllegalStateException("Keine aktive Datenbanktransaktion");
    }
    afterRollback.add(action);
  }

  public static synchronized void commit() throws ApplicationException
  {
    if (transactionObjekt == null)
    {
      Logger.warn("Commit! Keine Datenbank Transaktion gestartet!");
      return;
    }

    try
    {
      transactionObjekt.transactionCommit();
      fuehreCallbacksAus(afterCommit);
    }
    catch (RemoteException ex)
    {
      Logger.error("Datenbank Commit fehlgeschlagen. Rollback wird versucht.",
          ex);

      try
      {
        transactionObjekt.transactionRollback();
        transactionObjekt = null;
      }
      catch (RemoteException rollbackException)
      {
        ex.addSuppressed(rollbackException);
      }

      throw new ApplicationException(
          "Datenbank Transaktion kann nicht abgeschlossen werden!", ex);
    }
    finally
    {
      transactionObjekt = null;
      afterCommit.clear();
      afterRollback.clear();
    }
  }

  public static synchronized void rollback()
  {
    if (transactionObjekt == null)
    {
      Logger.warn("Rollback! Keine Datenbank Transaktion gestartet!");
      return;
    }

    try
    {
      transactionObjekt.transactionRollback();
      fuehreCallbacksAus(afterRollback);
    }
    catch (RemoteException ex)
    {
      Logger.error("Datenbankänderungen können nicht zurückgenommen werden!",
          ex);
    }
    finally
    {
      transactionObjekt = null;
      afterCommit.clear();
      afterRollback.clear();
    }
  }

  private static void fuehreCallbacksAus(List<Runnable> callbacks)
  {
    for (Runnable callback : new ArrayList<>(callbacks))
    {
      try
      {
        callback.run();
      }
      catch (Exception e)
      {
        Logger.error("Fehler beim Ausführen eines Transaktions-Callbacks", e);
      }
    }
  }
}
