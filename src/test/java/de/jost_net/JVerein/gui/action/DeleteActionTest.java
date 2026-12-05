package de.jost_net.JVerein.gui.action;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.mockito.MockedConstruction;

import de.jost_net.JVerein.gui.dialogs.YesNoCancelDialog;
import de.jost_net.JVerein.rmi.JVereinDBObject;
import de.willuhn.jameica.system.OperationCanceledException;

class DeleteActionTest
{
  @Test
  void cancellingConfirmationDoesNotDeleteObject() throws Exception
  {
    JVereinDBObject object = mock(JVereinDBObject.class);
    try (MockedConstruction<YesNoCancelDialog> dialogs = mockConstruction(
        YesNoCancelDialog.class, (dialog, context) ->
            when(dialog.open()).thenReturn(YesNoCancelDialog.CANCEL)))
    {
      assertThrows(OperationCanceledException.class,
          () -> new DeleteAction().handleAction(object));

      verify(dialogs.constructed().get(0)).open();
      verify(object, never()).delete();
    }
  }
}
