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

package de.jost_net.JVerein.gui.parts;

import java.rmi.RemoteException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import de.jost_net.JVerein.gui.control.FilterControl;
import de.jost_net.JVerein.keys.Filter;
import de.jost_net.JVerein.rmi.JVereinDBObject;
import de.willuhn.datasource.BeanUtil;
import de.willuhn.datasource.GenericIterator;
import de.willuhn.datasource.rmi.DBObject;
import de.willuhn.datasource.rmi.Listener;
import de.willuhn.jameica.gui.Action;
import de.willuhn.jameica.gui.GUI;
import de.willuhn.jameica.gui.parts.table.Feature;
import de.willuhn.jameica.gui.parts.table.Feature.Context;
import de.willuhn.jameica.messaging.Message;
import de.willuhn.jameica.messaging.MessageConsumer;
import de.willuhn.jameica.messaging.QueryMessage;
import de.willuhn.jameica.system.Application;
import de.willuhn.logging.Logger;

public class AutoUpdateTablePart extends JVereinTablePart
{

  private Listener storeListener = new StoreListener();

  private FilterControl control;

  private MessageConsumer consumer;

  private StoreConsumer deleteConsumer;

  public AutoUpdateTablePart(FilterControl control, List<?> list, Action action)
  {
    super(list, action);
    this.control = control;
  }

  public AutoUpdateTablePart(Action action)
  {
    super(action);
  }

  public AutoUpdateTablePart(List<?> list, Action action)
  {
    super(list, action);
  }

  @SuppressWarnings("rawtypes")
  public AutoUpdateTablePart(GenericIterator list, Action action)
  {
    super(list, action);
  }

  @Override
  public void addItem(final Object object, int index, boolean checked)
      throws RemoteException
  {
    super.addItem(object, index, checked);
    ((DBObject) object).removeStoreListener(this.storeListener);
    ((DBObject) object).addStoreListener(this.storeListener);
  }

  @Override
  protected Context createFeatureEventContext(Feature.Event e, Object data)
  {
    Context ctx = super.createFeatureEventContext(e, data);

    if (e == Feature.Event.PAINT && ctx.control != null
        && !ctx.control.isDisposed() && consumer == null
        && deleteConsumer == null)
    {
      final MessageConsumer store = new StoreConsumer(false);
      final StoreConsumer delete = new StoreConsumer(true);

      consumer = store;
      deleteConsumer = delete;

      Application.getMessagingFactory()
          .getMessagingQueue("jverein.dbobject.store")
          .registerMessageConsumer(store);

      ctx.control.addDisposeListener(ev -> {
        Application.getMessagingFactory()
            .getMessagingQueue("jverein.dbobject.store")
            .unRegisterMessageConsumer(store);
        consumer = null;
      });

      Application.getMessagingFactory()
          .getMessagingQueue("jverein.dbobject.delete")
          .registerMessageConsumer(delete);

      ctx.control.addDisposeListener(ev -> {
        Application.getMessagingFactory()
            .getMessagingQueue("jverein.dbobject.delete")
            .unRegisterMessageConsumer(delete);
        deleteConsumer = null;
      });
    }
    return ctx;
  }

  /**
   * Der Listener ueberwacht das speichern von Objekten und aktuelisiert die
   * Objekte in der Tabelle.
   */
  private class StoreListener implements de.willuhn.datasource.rmi.Listener
  {

    @Override
    public void handleEvent(final de.willuhn.datasource.rmi.Event e)
        throws RemoteException
    {
      GUI.getDisplay().syncExec(() -> {
        try
        {
          updateItem(e.getObject(), e.getObject());
        }
        catch (Exception ex)
        {
          Logger.info("Fehler beim Aktualisieren der Liste " + ex.getMessage());
        }
      });
    }
  }

  /**
   * Beim Speichern eine DBObjects wir geprüft, ob es in die Aktuelle Liste
   * passt, wenn es fehlt, wird es hinzugefügt, wenn es nicht passt, entfernt.
   * Damit es funktioniert, muss control angegeben, und der Filter.ID
   * implementiert sein.
   */
  private class StoreConsumer implements MessageConsumer
  {
    private boolean isDelete;

    StoreConsumer(boolean isDelete)
    {
      this.isDelete = isDelete;
    }

    @Override
    public void handleMessage(Message message) throws Exception
    {
      final QueryMessage m = (QueryMessage) message;
      if (m.getData() instanceof JVereinDBObject object)
      {
        if (control != null && control.getObjectClass() != null
            && control.getObjectClass().isAssignableFrom(object.getClass()))
        {
          GUI.getDisplay().syncExec(() -> {
            try
            {
              boolean found = false;
              for (Object item : getItems())
              {
                if (BeanUtil.equals(item, object))
                {
                  found = true;
                  break;
                }
              }

              if (isDelete)
              {
                if (found)
                {
                  removeItem(object);
                }
                return;
              }

              Map<Filter, Object> filter = new HashMap<>(control.getFilter());
              filter.put(Filter.ID, object.getID());
              boolean matches = object.getList(filter).size() > 0;

              if (matches && !found)
              {
                addItem(object);
              }
              else if (!matches && found)
              {
                removeItem(object);
              }
              else if (found)
              {
                updateItem(object, object);
              }
            }
            catch (Exception ex)
            {
              Logger.info(
                  "Fehler beim Aktualisieren der Liste " + ex.getMessage());
            }
          });
        }
      }
    }

    @Override
    public Class<?>[] getExpectedMessageTypes()
    {
      return new Class[] { QueryMessage.class };
    }

    @Override
    public boolean autoRegister()
    {
      return false;
    }
  }
}
