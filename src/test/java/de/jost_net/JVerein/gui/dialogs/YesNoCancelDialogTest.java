package de.jost_net.JVerein.gui.dialogs;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.mockito.MockedConstruction;
import org.mockito.Mockito;

import de.jost_net.JVerein.gui.action.DeleteAction;
import de.jost_net.JVerein.rmi.JVereinDBObject;
import de.willuhn.jameica.system.OperationCanceledException;

class YesNoCancelDialogTest
{
  @Test
  void cancelledDeletionDoesNotDeleteObject() throws Exception
  {
    JVereinDBObject object = mock(JVereinDBObject.class);
    try (MockedConstruction<YesNoCancelDialog> dialogs = Mockito
        .mockConstruction(YesNoCancelDialog.class, (dialog, context) ->
            when(dialog.open()).thenReturn(YesNoCancelDialog.CANCEL)))
    {
      assertThrows(OperationCanceledException.class,
          () -> new DeleteAction().handleAction(object));
      verify(dialogs.constructed().get(0)).setCancelDefault(true);
      verify(object, never()).delete();
    }
  }
}
