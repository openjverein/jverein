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
import java.util.concurrent.Callable;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.rmi.Version;
import de.willuhn.datasource.rmi.DBObject;
import de.willuhn.logging.Logger;
import de.willuhn.util.ApplicationException;

public class DBTransaction
{
  private DBObject transactionObject;

  private static final ThreadLocal<DBTransaction> CURRENT = new ThreadLocal<>();

  private static final Object GLOBAL_LOCK = new Object();

  private volatile boolean rollbackOnly = false;

  private final List<Runnable> afterRollback = new ArrayList<>();

  private Status status = Status.ACTIVE;

  private enum Status
  {
    ACTIVE,
    COMMITTED,
    ROLLED_BACK,
    COMMIT_UNKNOWN,
    ROLLBACK_FAILED
  }

  private DBTransaction() throws ApplicationException
  {
    try
    {
      transactionObject = Einstellungen.getDBService()
          .createObject(Version.class, null);

      transactionObject.transactionBegin();
    }
    catch (RemoteException ex)
    {
      throw new ApplicationException(
          "Datenbank Transaktion kann nicht gestartet werden!", ex);
    }
  }

  /**
   * Führt einen Codeblock innerhalb einer Transaktion aus.
   *
   * @param runnable
   *          auszuführender Code
   * @throws Exception
   *           bei einem Fehler
   */
  public static void run(ThrowingRunnable runnable) throws Exception
  {
    call(() -> {
      runnable.run();
      return null;
    });
  }

  /**
   * Liefert die aktuelle Transaktion des Threads.
   *
   * @return aktuelle Transaktion oder null.
   */
  public static DBTransaction getCurrentTransaction()
  {
    return CURRENT.get();
  }

  /**
   * Führt einen Codeblock innerhalb einer Transaktion aus.
   *
   * @param callable
   *          auszuführender Code
   * @return Ergebnis des Codeblocks
   * @throws Exception
   *           bei einem Fehler
   */
  public static <T> T call(Callable<T> callable) throws Exception
  {
    DBTransaction current = CURRENT.get();

    if (current != null)
    {
      if (current.status != Status.ACTIVE)
      {
        throw new IllegalStateException(
            "Die Transaktion ist bereits abgeschlossen.");
      }

      try
      {
        return callable.call();
      }
      catch (Exception | Error ex)
      {
        if (current.status == Status.ACTIVE)
          current.rollbackOnly = true;
        throw ex;
      }
    }

    List<Runnable> callbacks = null;
    T result = null;
    Throwable thrown = null;

    synchronized (GLOBAL_LOCK)
    {
      DBTransaction transaction = new DBTransaction();
      CURRENT.set(transaction);

      try
      {
        try
        {
          result = callable.call();
        }
        catch (Exception | Error ex)
        {
          callbacks = transaction.rollback(ex);
          thrown = ex;
        }

        if (thrown == null)
        {
          if (transaction.rollbackOnly)
          {
            IllegalStateException ex = new IllegalStateException(
                "Die Transaktion wurde als fehlgeschlagen markiert.");
            callbacks = transaction.rollback(ex);
            thrown = ex;
          }
          else
          {
            try
            {
              transaction.commit();
            }
            catch (Exception | Error ex)
            {
              thrown = ex;
            }
          }
        }
      }
      finally
      {
        CURRENT.remove();
      }
    }

    if (callbacks != null)
      fuehreCallbacksAus(callbacks);

    if (thrown instanceof Exception)
      throw (Exception) thrown;
    if (thrown instanceof Error)
      throw (Error) thrown;

    return result;
  }

  /**
   * Führt einen Commit aus.
   */
  private void commit() throws ApplicationException
  {
    if (status != Status.ACTIVE)
      return;

    if (rollbackOnly)
    {
      throw new IllegalStateException(
          "Die Transaktion wurde zum Rollback vorgemerkt.");
    }

    try
    {
      transactionObject.transactionCommit();
      status = Status.COMMITTED;
      afterRollback.clear();
    }
    catch (RemoteException ex)
    {
      status = Status.COMMIT_UNKNOWN;
      afterRollback.clear();
      Logger.error("Datenbank Transaktion befindet sich nach einem "
          + "Commit-Fehler in einem unbekannten Zustand.", ex);
      throw new ApplicationException(
          "Datenbank Transaktion kann nicht abgeschlossen werden!", ex);
    }
  }

  /**
   * Führt ein Rollback aus.
   *
   * @param originalException
   *          ursprünglicher Fehler
   */
  private List<Runnable> rollback(Throwable originalException)
  {
    List<Runnable> callbacks = null;

    if (status != Status.ACTIVE)
      return null;

    try
    {
      transactionObject.transactionRollback();
      status = Status.ROLLED_BACK;

      callbacks = new ArrayList<>(afterRollback);
      afterRollback.clear();
    }
    catch (RemoteException ex)
    {
      status = Status.ROLLBACK_FAILED;
      Logger.error("Datenbankänderungen können nicht zurückgenommen werden!",
          ex);

      originalException.addSuppressed(ex);
    }

    return callbacks;
  }

  public static void afterRollback(Runnable action)
  {
    DBTransaction current = CURRENT.get();

    if (current == null)
      return;

    if (current.status == Status.ACTIVE)
      current.afterRollback.add(action);
  }

  private static void fuehreCallbacksAus(List<Runnable> callbacks)
  {
    for (Runnable callback : callbacks)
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

  /**
   * Ausführbarer Codeblock, der Exceptions werfen darf.
   */
  @FunctionalInterface
  public interface ThrowingRunnable
  {
    void run() throws Exception;
  }
}
