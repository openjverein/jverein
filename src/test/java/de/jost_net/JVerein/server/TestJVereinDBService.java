package de.jost_net.JVerein.server;

import java.rmi.RemoteException;

public class TestJVereinDBService extends JVereinDBServiceImpl
{
  private static final long serialVersionUID = 1L;

  public TestJVereinDBService() throws RemoteException
  {
    super(new DBSupportH2v2Impl());
  }

  @Override
  protected boolean getAutoCommit() throws RemoteException
  {
    return false;
  }
}
