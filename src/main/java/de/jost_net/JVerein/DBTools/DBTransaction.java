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
import java.util.concurrent.locks.ReentrantLock;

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

  private static DBTransaction ACTIVE;

  private final ReentrantLock lock = new ReentrantLock(true);

  private volatile boolean completed = false;

  private volatile boolean rollbackOnly = false;

  private final List<Runnable> afterCommit = new ArrayList<>();

  private final List<Runnable> afterRollback = new ArrayList<>();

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

    // Bereits innerhalb einer Transaktion: Bestehende Transaktion verwenden.
    if (current != null)
    {
      try
      {
        return callable.call();
      }
      catch (Exception | Error ex)
      {
        current.rollbackOnly = true;
        throw ex;
      }
    }

    DBTransaction transaction;

    // Globale Prüfung und Erzeugung atomar durchführen.
    synchronized (GLOBAL_LOCK)
    {
      if (ACTIVE != null)
      {
        throw new IllegalStateException(
            "Es läuft bereits eine andere Datenbanktransaktion.");
      }

      // Erst nach erfolgreichem transactionBegin wird ACTIVE gesetzt.
      transaction = new DBTransaction();
      ACTIVE = transaction;
    }

    CURRENT.set(transaction);

    try
    {
      T result = callable.call();

      if (transaction.rollbackOnly)
      {
        throw new IllegalStateException(
            "Die Transaktion wurde als fehlgeschlagen markiert.");
      }

      transaction.commit();

      return result;
    }
    catch (Exception | Error ex)
    {
      transaction.rollback(ex);
      throw ex;
    }
    finally
    {
      CURRENT.remove();

      synchronized (GLOBAL_LOCK)
      {
        if (ACTIVE == transaction)
          ACTIVE = null;
      }
    }
  }

  /**
   * Führt einen Codeblock mit diesem Transaktionskontext aus.
   *
   * Kann auch in einem anderen Thread aufgerufen werden.
   *
   * @param runnable
   *          auszuführender Code
   * @throws Exception
   *           bei einem Fehler
   */
  public void runInContext(ThrowingRunnable runnable) throws Exception
  {
    DBTransaction previous = CURRENT.get();

    if (previous != null && previous != this)
    {
      throw new IllegalStateException(
          "Ein anderer Transaktionskontext ist bereits aktiv.");
    }

    lock.lock();

    try
    {
      if (completed)
      {
        throw new IllegalStateException(
            "Die Transaktion ist bereits abgeschlossen.");
      }

      CURRENT.set(this);

      try
      {
        runnable.run();
      }
      catch (Exception | Error ex)
      {
        rollbackOnly = true;
        throw ex;
      }
    }
    finally
    {
      if (previous == null)
        CURRENT.remove();
      else
        CURRENT.set(previous);

      lock.unlock();
    }
  }

  /**
   * Führt einen Commit aus.
   */
  private void commit() throws ApplicationException
  {
    List<Runnable> callbacks;

    lock.lock();

    try
    {
      if (completed)
        return;

      if (rollbackOnly)
      {
        throw new IllegalStateException(
            "Die Transaktion wurde zum Rollback vorgemerkt.");
      }

      try
      {
        transactionObject.transactionCommit();
        completed = true;

        callbacks = new ArrayList<>(afterCommit);

        afterCommit.clear();
        afterRollback.clear();
      }
      catch (RemoteException ex)
      {
        throw new ApplicationException(
            "Datenbank Transaktion kann nicht abgeschlossen werden!", ex);
      }
    }
    finally
    {
      lock.unlock();
    }

    // Erst nach Freigabe des Locks ausführen
    fuehreCallbacksAus(callbacks);
  }

  /**
   * Führt ein Rollback aus.
   *
   * @param originalException
   *          ursprünglicher Fehler
   */
  private void rollback(Throwable originalException)
  {
    List<Runnable> callbacks = null;

    lock.lock();

    try
    {
      if (completed)
        return;

      try
      {
        transactionObject.transactionRollback();
        completed = true;

        callbacks = new ArrayList<>(afterRollback);

        afterCommit.clear();
        afterRollback.clear();
      }
      catch (RemoteException ex)
      {
        Logger.error("Datenbankänderungen können nicht zurückgenommen werden!",
            ex);

        originalException.addSuppressed(ex);
      }
    }
    finally
    {
      lock.unlock();
    }

    if (callbacks != null)
      fuehreCallbacksAus(callbacks);
  }

  public static void afterCommit(Runnable action)
  {
    DBTransaction current = CURRENT.get();

    if (current == null)
      throw new IllegalStateException("Keine aktive Datenbanktransaktion");

    current.lock.lock();
    try
    {
      if (current.completed || current.rollbackOnly)
        throw new IllegalStateException("Transaktion nicht mehr verwendbar");

      current.afterCommit.add(action);
    }
    finally
    {
      current.lock.unlock();
    }
  }

  public static void afterRollback(Runnable action)
  {
    DBTransaction current = CURRENT.get();

    if (current == null)
      throw new IllegalStateException("Keine aktive Datenbanktransaktion");

    current.lock.lock();
    try
    {
      if (current.completed)
        throw new IllegalStateException("Transaktion bereits abgeschlossen");

      current.afterRollback.add(action);
    }
    finally
    {
      current.lock.unlock();
    }
  }

  private void fuehreCallbacksAus(List<Runnable> callbacks)
  {
    DBTransaction previous = CURRENT.get();

    if (previous == this)
      CURRENT.remove();

    try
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
    finally
    {
      if (previous == this)
        CURRENT.set(this);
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
