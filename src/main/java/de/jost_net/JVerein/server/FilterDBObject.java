package de.jost_net.JVerein.server;

import java.rmi.RemoteException;
import java.util.Map;
import java.util.Set;

import de.jost_net.JVerein.keys.Filter;
import de.willuhn.datasource.rmi.DBIterator;
import de.willuhn.datasource.rmi.DBObject;
import de.willuhn.util.ApplicationException;

public interface FilterDBObject<T extends DBObject>
{
  Set<Filter> getSupportedFilters();

  DBIterator<T> getList(Map<Filter, Object> filter)
      throws RemoteException, ApplicationException;

  Class<T> getType();
}
