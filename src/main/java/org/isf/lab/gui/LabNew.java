/*
 * Open Hospital (www.open-hospital.org)
 * Copyright © 2006-2023 Informatici Senza Frontiere (info@informaticisenzafrontiere.org)
 *
 * Open Hospital is a free and open source software for healthcare data management.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * https://www.gnu.org/licenses/gpl-3.0-standalone.html
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
package org.isf.lab.gui;

import java.awt.AWTEvent;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EventListener;
import java.util.List;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.event.EventListenerList;
import javax.swing.event.TableModelListener;
import javax.swing.table.DefaultTableModel;

import org.isf.admission.manager.AdmissionBrowserManager;
import org.isf.admission.model.Admission;
import org.isf.exa.gui.ExamBloc;
import org.isf.exa.manager.BlockBrowsingManager;
import org.isf.exa.manager.ExamBrowsingManager;
import org.isf.exa.manager.ExamRowBrowsingManager;
import org.isf.exa.model.Block;
import org.isf.exa.model.Exam;
import org.isf.exa.model.ExamRow;
import org.isf.generaldata.MessageBundle;
import org.isf.lab.manager.LabManager;
import org.isf.lab.model.Laboratory;
import org.isf.lab.model.LaboratoryRow;
import org.isf.lab.model.LaboratoryStatus;
import org.isf.menu.gui.MainMenu;
import org.isf.menu.manager.Context;
import org.isf.prescriber.gui.PrescriberEdit;
import org.isf.prescriber.manager.PrescriberBrowserManager;
import org.isf.prescriber.model.Prescriber;
import org.isf.patient.gui.SelectPatient;
import org.isf.patient.gui.SelectPatient.SelectionListener;
import org.isf.patient.model.Patient;
import org.isf.priceslist.model.Price;
import org.isf.utils.exception.OHServiceException;
import org.isf.utils.exception.gui.OHServiceExceptionUtil;
import org.isf.utils.jobjects.GoodDateTimeSpinnerChooser;
import org.isf.utils.jobjects.MessageDialog;
import org.isf.utils.jobjects.ModalJFrame;
import org.isf.utils.jobjects.OhTableModelBlockExam;
import org.isf.utils.jobjects.OhTableModelExam;
import org.isf.utils.time.RememberDates;
import org.isf.utils.time.TimeTools;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class LabNew extends ModalJFrame implements SelectionListener {

	private static final Logger LOGGER = LoggerFactory.getLogger(LabNew.class);

	//LISTENER INTERFACE --------------------------------------------------------
	private EventListenerList labListener = new EventListenerList();

	public interface LabListener extends EventListener {

		void labInserted();
		void prescribersUpdated();
	}

	public void addLabListener(LabListener l) {
		labListener.add(LabListener.class, l);

	}

	private void firePrescribersUpdated() {
		EventListener[] listeners = labListener.getListeners(LabListener.class);
		for (EventListener listener : listeners) {
			((LabListener) listener).prescribersUpdated();
		}
	}

	private void fireLabInserted() {
		new AWTEvent(new Object(), AWTEvent.RESERVED_ID_MAX + 1) {

			private static final long serialVersionUID = 1L;
		};

		EventListener[] listeners = labListener.getListeners(LabListener.class);
		for (EventListener listener : listeners) {
			((LabListener) listener).labInserted();
		}
	}

	// ---------------------------------------------------------------------------

	@Override
	public void patientSelected(Patient patient) {
		patientSelected = patient;
		// INTERFACE
		jTextFieldPatient.setText(patientSelected.getName());
		jTextFieldPatient.setEditable(false);
		jButtonPickPatient.setText(MessageBundle.getMessage("angal.labnew.changepatient"));
		jButtonPickPatient.setToolTipText(MessageBundle.getMessage("angal.labnew.tooltip.changethepatientassociatedwiththisexams")); //$NON-NLS-1$
		jButtonPickPatient.setEnabled(!lockPatient);
		jButtonTrashPatient.setEnabled(!lockPatient);
		String inOut = getIsAdmitted();
		if (inOut.equalsIgnoreCase("O")) {
			jRadioButtonOPD.setSelected(true);
		} else {
			jRadioButtonIPD.setSelected(true);
		}
	}

	private static final long serialVersionUID = 1L;
	private JTable jTableExams;
	private JScrollPane jScrollPaneTable;
	private JPanel jPanelNorth;
	private JButton jButtonRemoveItem;
	private JButton jButtonAddExam;
	private JButton jButtonAddBlockExam;
	private JButton jButtonBloc;
	private JPanel jPanelExamButtons;
	private JPanel jPanelEast;
	private JPanel jPanelSouth;
	private JPanel jPanelDate;
	private JPanel jPanelPatient;
	private JLabel jLabelPatient;
	private JTextField jTextFieldPatient;
	private JButton jButtonPickPatient;
	private JTextField jTextFieldPrescriber;
	private JButton jButtonTrashPatient;
	private JLabel jLabelDate;
	private GoodDateTimeSpinnerChooser jCalendarDate;
	private JPanel jPanelMaterial;
	private JComboBox<String> jComboBoxMaterial;
	private JComboBox<String> jComboBoxPrescriber;
	private JPanel jPanelResults;
	private JPanel jPanelNote;
	private JPanel jPanelButtons;
	private JButton jButtonOK;
	private JButton jButtonCancel;
	private JTextArea jTextAreaNote;
	private JScrollPane jScrollPaneNote;
	private JRadioButton jRadioButtonOPD;
	private JRadioButton jRadioButtonIPD;
	private JPanel jOpdIpdPanel;

	private static final Dimension PATIENT_DIMENSION = new Dimension(200, 20);
	private static final Dimension LABEL_DIMENSION = new Dimension(90, 20);
	private static final int EAST_WIDTH = 200;
	private static final int COMPONENT_HEIGHT = 20;
	private static final int RESULT_HEIGHT = 200;

	private Object[] examClasses = { Exam.class, String.class };
	private String[] examColumnNames = {
			MessageBundle.getMessage("angal.common.exam.txt").toUpperCase(),
			MessageBundle.getMessage("angal.common.result.txt").toUpperCase()
	};
	private int[] examColumnWidth = { 200, 150 };
	private boolean[] examResizable = { true, false };

	private Patient patientSelected;
	private Laboratory selectedLab;
	private boolean lockPatient;

	// Admission
	private AdmissionBrowserManager admissionBrowserManager = Context.getApplicationContext().getBean(AdmissionBrowserManager.class);

	// Materials
	private LabManager labManager = Context.getApplicationContext().getBean(LabManager.class);
	private List<String> matList = labManager.getMaterialList();

	// Exams (ALL)
	private ExamBrowsingManager examBrowsingManager = Context.getApplicationContext().getBean(ExamBrowsingManager.class);
	private BlockBrowsingManager blockBrowsingManager = Context.getApplicationContext().getBean(BlockBrowsingManager.class);
	private List<Exam> exaArray;

	// Results (ALL)
	private ExamRowBrowsingManager examRowBrowsingManager = Context.getApplicationContext().getBean(ExamRowBrowsingManager.class);

	// Arrays for this Patient
	private List<List<LaboratoryRow>> examResults = new ArrayList<>();
	private List<Laboratory> examItems = new ArrayList<>();
	private ExamTableModel jTableModel;
	private JTextField jTextFieldExamResult;

	public LabNew(JFrame owner) {
		try {
			exaArray = examBrowsingManager.getExams();
		} catch (OHServiceException e) {
			exaArray = null;
			OHServiceExceptionUtil.showMessages(e);
		}

		initComponents();
		setLocationRelativeTo(null);
		setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
		setTitle(MessageBundle.getMessage("angal.labnew.title"));
		showAsModal(owner);
	}

	public LabNew(JFrame owner, Patient patient) {
		this(owner, patient, false);
	}

	public LabNew(JFrame owner, Patient patient, boolean lockPatient) {
		this.lockPatient = lockPatient;
		patientSelected = patient;

		try {
			exaArray = examBrowsingManager.getExams();
		} catch (OHServiceException e) {
			exaArray = null;
			OHServiceExceptionUtil.showMessages(e);
		}

		initComponents();
		setLocationRelativeTo(null);
		setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
		setTitle(MessageBundle.getMessage("angal.labnew.title"));

		if (patientSelected != null) {
			patientSelected(patientSelected);
		}
		showAsModal(owner);
	}

	private void initComponents() {
		add(getJPanelNorth(), BorderLayout.NORTH);
		add(getJScrollPaneTable(), BorderLayout.CENTER);
		add(getJPanelEast(), BorderLayout.EAST);
		add(getJPanelSouth(), BorderLayout.SOUTH);
		pack();
	}

	private JScrollPane getJScrollPaneNote() {
		if (jScrollPaneNote == null) {
			jScrollPaneNote = new JScrollPane();
			jScrollPaneNote.setViewportView(getJTextAreaNote());
		}
		return jScrollPaneNote;
	}

	private JTextArea getJTextAreaNote() {
		if (jTextAreaNote == null) {
			jTextAreaNote = new JTextArea(3, 50);
			jTextAreaNote.setText("");
			jTextAreaNote.addKeyListener(new KeyListener() {

				@Override
				public void keyTyped(KeyEvent e) {
					selectedLab.setNote(jTextAreaNote.getText().trim());
					examItems.get(jTableExams.getSelectedRow()).setNote(jTextAreaNote.getText().trim());
				}

				@Override
				public void keyPressed(KeyEvent e) {
				}

				@Override
				public void keyReleased(KeyEvent e) {
				}
			});
		}
		return jTextAreaNote;
	}

	private JButton getJButtonCancel() {
		if (jButtonCancel == null) {
			jButtonCancel = new JButton(MessageBundle.getMessage("angal.common.cancel.btn"));
			jButtonCancel.setMnemonic(MessageBundle.getMnemonic("angal.common.cancel.btn.key"));
			jButtonCancel.addActionListener(actionEvent -> dispose());
		}
		return jButtonCancel;
	}

	private JButton getJButtonOK() {
		if (jButtonOK == null) {
			jButtonOK = new JButton(MessageBundle.getMessage("angal.common.ok.btn"));
			jButtonOK.setMnemonic(MessageBundle.getMnemonic("angal.common.ok.btn.key"));
			jButtonOK.addActionListener(actionEvent -> {

				LocalDateTime newDate;
				try {
					newDate = jCalendarDate.getLocalDateTime();
				} catch (Exception e1) {
					MessageDialog.error(this, "angal.lab.pleaseinsertavalidexamdate.msg");
					return;
				}
				if (newDate.isAfter(TimeTools.getNow())) {
					MessageDialog.error(this, "angal.lab.futuredatenotallowed.msg");
					return;
				}
				RememberDates.setLastLabExamDate(newDate);
				String inOut = jRadioButtonOPD.isSelected() ? "O" : "I";

				String prescriber = jTextFieldPrescriber != null ? jTextFieldPrescriber.getText().trim() : "";

				int row = 0;
				for (Laboratory lab : examItems) {
					lab.setLabDate(newDate);
					lab.setInOutPatient(inOut);
					lab.setPatient(patientSelected);
					lab.setPrescriber(prescriber);
					lab.setStatus(LaboratoryStatus.open.toString());
					int procedure = lab.getExam().getProcedure();
					row++;
				}

				try {
					labManager.newLaboratory2(examItems, examResults);
					fireLabInserted();
					firePrescribersUpdated();
					dispose();
				} catch (OHServiceException e1) {
					OHServiceExceptionUtil.showMessages(e1);
				}
			});
		}
		return jButtonOK;
	}

	private String getIsAdmitted() {
		Admission adm = admissionBrowserManager.getCurrentAdmission(patientSelected);
		return (adm == null ? "O" : "I");
	}

	private JPanel getJPanelButtons() {
		if (jPanelButtons == null) {
			jPanelButtons = new JPanel();
			jPanelButtons.add(getJButtonOK());
			jPanelButtons.add(getJButtonBloc());
			jPanelButtons.add(getJButtonCancel());
		}
		return jPanelButtons;
	}

	private JButton getJButtonBloc() {
		if (jButtonBloc == null) {
			jButtonBloc = new JButton(MessageBundle.getMessage("angal.common.bloc"));
			jButtonBloc.setMnemonic(KeyEvent.VK_D);
			jButtonBloc.addActionListener(actionEvent -> {
				ExamBloc examBloc = new ExamBloc();
				examBloc.setVisible(true);
			});
		}
		return jButtonBloc;
	}

	private JPanel getJPanelNote() {
		if (jPanelNote == null) {
			jPanelNote = new JPanel();
			jPanelNote.setLayout(new BoxLayout(jPanelNote, BoxLayout.Y_AXIS));
			jPanelNote.setBorder(BorderFactory.createTitledBorder(
					BorderFactory.createLineBorder(Color.LIGHT_GRAY), MessageBundle.getMessage("angal.labnew.note")));
			jPanelNote.add(getJScrollPaneNote());
		}
		return jPanelNote;
	}

	private JPanel getJPanelResults() {
		if (jPanelResults == null) {
			jPanelResults = new JPanel();
			jPanelResults.setPreferredSize(new Dimension(EAST_WIDTH, RESULT_HEIGHT));
			jPanelResults.setBorder(BorderFactory.createTitledBorder(
					BorderFactory.createLineBorder(Color.LIGHT_GRAY), MessageBundle.getMessage("angal.common.result.txt")));
		} else {
			jPanelResults.removeAll();
			int selectedRow = jTableExams.getSelectedRow();
			Exam selectedExam = selectedLab.getExam();

			if (selectedExam.getProcedure() == 1) {
				JTextField txtResultValue = new JTextField();
				JComboBox<String> jComboBoxExamResults = new JComboBox<>();
				jComboBoxExamResults.setMaximumSize(new Dimension(EAST_WIDTH, COMPONENT_HEIGHT));
				jComboBoxExamResults.setMinimumSize(new Dimension(EAST_WIDTH, COMPONENT_HEIGHT));
				jComboBoxExamResults.setPreferredSize(new Dimension(EAST_WIDTH, COMPONENT_HEIGHT));
				txtResultValue.setMaximumSize(new Dimension(EAST_WIDTH, COMPONENT_HEIGHT));
				txtResultValue.setMinimumSize(new Dimension(EAST_WIDTH, COMPONENT_HEIGHT));
				txtResultValue.setPreferredSize(new Dimension(EAST_WIDTH, COMPONENT_HEIGHT));
				List<ExamRow> exaRowArray;
				try {
					exaRowArray = examRowBrowsingManager.getExamRowByExamCode(selectedExam.getCode());
				} catch (OHServiceException ex) {
					exaRowArray = null;
					LOGGER.error(ex.getMessage(), ex);
				}
				// no default result
				if (selectedExam.getDefaultResult().isEmpty()) {
					jComboBoxExamResults.addItem(" ");
				}
				if (exaRowArray != null) {
					for (ExamRow exaRow : exaRowArray) {
						if (selectedExam.getCode().compareTo(exaRow.getExamCode().getCode()) == 0) {
							jComboBoxExamResults.addItem(exaRow.getDescription());
						}
					}
				}
				jComboBoxExamResults.setSelectedItem(selectedLab.getResult());
				jComboBoxExamResults.addActionListener(actionEvent -> {
					selectedLab.setResult(jComboBoxExamResults.getSelectedItem().toString());
					examItems.set(selectedRow, selectedLab);
					jTableExams.updateUI();
				});
				if (jComboBoxExamResults.getItemCount() > 0) {
					jPanelResults.add(jComboBoxExamResults);
				} else {
					jPanelResults.add(new JLabel(selectedExam.getDefaultResult()));
				}

			} else if (selectedExam.getProcedure() == 2) {

				jPanelResults.removeAll();
				jPanelResults.setLayout(new BoxLayout(jPanelResults, BoxLayout.Y_AXIS));

				List<LaboratoryRow> checking = examResults.get(jTableExams.getSelectedRow());
				JPanel resultsContainer = new JPanel();
				resultsContainer.setLayout(new GridLayout(0, 1, 5, 5));
				JScrollPane resultsContainerScroll = new JScrollPane(resultsContainer);
				resultsContainerScroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED);
				resultsContainerScroll.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED);
				resultsContainerScroll.setBounds(0, 0, EAST_WIDTH, RESULT_HEIGHT);
				jPanelResults.add(resultsContainerScroll);
				List<ExamRow> exaRowArray;
				try {
					exaRowArray = examRowBrowsingManager.getExamRowByExamCode(selectedExam.getCode());
				} catch (OHServiceException ex) {
					exaRowArray = null;
					LOGGER.error(ex.getMessage(), ex);
				}
				if (exaRowArray != null) {
					for (ExamRow exaRow : exaRowArray) {
						if (selectedExam.getCode().compareTo(exaRow.getExamCode().getCode()) == 0) {

							LaboratoryRow matchingLabRow = null;
							for (LaboratoryRow lr : checking) {
								if (lr.getDescription().equals(exaRow.getDescription())) {
									matchingLabRow = lr;
									break;
								}
							}

							boolean checked = (matchingLabRow != null);
							LaboratoryRow labRow = checked ? matchingLabRow : new LaboratoryRow();
							if (!checked) {
								labRow.setDescription(exaRow.getDescription());
							}

							resultsContainer.add(new Procedure2RowPanel(labRow, checking, checked));
						}
					}
				}
			} else if (selectedExam.getProcedure() == 3) {
				jTextFieldExamResult = new JTextField();
				jTextFieldExamResult.setMaximumSize(new Dimension(EAST_WIDTH, COMPONENT_HEIGHT));
				jTextFieldExamResult.setMinimumSize(new Dimension(EAST_WIDTH, COMPONENT_HEIGHT));
				jTextFieldExamResult.setPreferredSize(new Dimension(EAST_WIDTH, COMPONENT_HEIGHT));

				jTextFieldExamResult.setText(selectedLab.getResult());

				jTextFieldExamResult.getDocument().addDocumentListener(new DocumentListener() {

					@Override
					public void removeUpdate(DocumentEvent e) {
						selectedLab.setResult(jTextFieldExamResult.getText());
						jTableExams.updateUI();
					}

					@Override
					public void insertUpdate(DocumentEvent e) {
						selectedLab.setResult(jTextFieldExamResult.getText());
						jTableExams.updateUI();
					}

					@Override
					public void changedUpdate(DocumentEvent e) {
						// TODO Auto-generated method stub
					}
				});

				jPanelResults.add(jTextFieldExamResult);
			}
		}
		return jPanelResults;
	}

	public class Procedure2RowPanel extends JPanel {

		private static final long serialVersionUID = 1L;

		public Procedure2RowPanel(LaboratoryRow labRow, List<LaboratoryRow> selectedList, boolean isChecked) {
			setLayout(new BorderLayout(5, 0));
			setBackground(Color.WHITE);

			JCheckBox checkBox = new JCheckBox(labRow.getDescription());
			checkBox.setSelected(isChecked);
			checkBox.setBackground(Color.WHITE);

			JTextField txtValue = new JTextField();
			txtValue.setPreferredSize(new Dimension(60, COMPONENT_HEIGHT));
			txtValue.setText(labRow.getResValue() != null ? labRow.getResValue() : "");
			txtValue.setEnabled(isChecked);

			checkBox.addActionListener(actionEvent -> {
				if (checkBox.isSelected()) {
					txtValue.setEnabled(true);
					if (!selectedList.contains(labRow)) {
						selectedList.add(labRow);
					}
				} else {
					txtValue.setEnabled(false);
					txtValue.setText("");
					labRow.setResValue("");
					selectedList.remove(labRow);
				}
			});

			txtValue.getDocument().addDocumentListener(new DocumentListener() {
				private void updateValue() {
					if (checkBox.isSelected()) {
						labRow.setResValue(txtValue.getText().trim());
					}
				}

				@Override
				public void insertUpdate(DocumentEvent e) { updateValue(); }

				@Override
				public void removeUpdate(DocumentEvent e) { updateValue(); }

				@Override
				public void changedUpdate(DocumentEvent e) { updateValue(); }
			});

			add(checkBox, BorderLayout.CENTER);
			add(txtValue, BorderLayout.EAST);
		}
	}

	private JComboBox<String> getJComboBoxMaterial() {
		if (jComboBoxMaterial == null) {
			jComboBoxMaterial = new JComboBox<>();
			for (String elem : matList) {
				jComboBoxMaterial.addItem(elem);
			}
			jComboBoxMaterial.addActionListener(actionEvent -> {
				selectedLab.setMaterial(labManager.getMaterialKey((String) jComboBoxMaterial.getSelectedItem()));
				examItems.get(jTableExams.getSelectedRow()).setMaterial(selectedLab.getMaterial());
			});
			jComboBoxMaterial.setPreferredSize(new Dimension(EAST_WIDTH, COMPONENT_HEIGHT));
			jComboBoxMaterial.setMaximumSize(new Dimension(EAST_WIDTH, COMPONENT_HEIGHT));
			jComboBoxMaterial.setEnabled(false);
		}
		return jComboBoxMaterial;
	}

	private JPanel getJPanelMaterial() {
		if (jPanelMaterial == null) {
			jPanelMaterial = new JPanel();
			jPanelMaterial.setLayout(new BoxLayout(jPanelMaterial, BoxLayout.Y_AXIS));
			jPanelMaterial.setBorder(BorderFactory.createTitledBorder(
					BorderFactory.createLineBorder(Color.LIGHT_GRAY), MessageBundle.getMessage("angal.labnew.material")));
			jPanelMaterial.add(getJComboBoxMaterial());
		}
		return jPanelMaterial;
	}

	private JLabel getJLabelDate() {
		if (jLabelDate == null) {
			jLabelDate = new JLabel(MessageBundle.getMessage("angal.common.date.txt"));
			jLabelDate.setPreferredSize(LABEL_DIMENSION);
		}
		return jLabelDate;
	}

	private JPanel getJOpdIpdPanel() {
		if (jOpdIpdPanel == null) {
			jOpdIpdPanel = new JPanel();

			jRadioButtonOPD = new JRadioButton(MessageBundle.getMessage("angal.labnew.opd.btn"));
			jRadioButtonIPD = new JRadioButton(MessageBundle.getMessage("angal.labnew.ip.btn"));

			ButtonGroup radioGroup = new ButtonGroup();
			radioGroup.add(jRadioButtonOPD);
			radioGroup.add(jRadioButtonIPD);

			jOpdIpdPanel.add(jRadioButtonOPD);
			jOpdIpdPanel.add(jRadioButtonIPD);

			jRadioButtonOPD.setSelected(true);
		}
		return jOpdIpdPanel;
	}

	private JButton getJButtonTrashPatient() {
		if (jButtonTrashPatient == null) {
			jButtonTrashPatient = new JButton();
			jButtonTrashPatient.setPreferredSize(new Dimension(25, 25));
			jButtonTrashPatient.setIcon(new ImageIcon("rsc/icons/remove_patient_button.png")); //$NON-NLS-1$
			jButtonTrashPatient.setToolTipText(MessageBundle.getMessage("angal.labnew.tooltip.removepatientassociationwiththisexam")); //$NON-NLS-1$
			jButtonTrashPatient.addActionListener(actionEvent -> {
				if (lockPatient) {
					return;
				}

				patientSelected = null;
				// INTERFACE
				jTextFieldPatient.setText("");
				jTextFieldPatient.setEditable(true);
                patientSelected = null;
				jButtonPickPatient.setText(MessageBundle.getMessage("angal.labnew.findpatient.btn"));
				jButtonPickPatient.setToolTipText(MessageBundle.getMessage("angal.labnew.tooltip.associateapatientwiththisexam")); //$NON-NLS-1$
				jButtonTrashPatient.setEnabled(false);
			});
		}
		return jButtonTrashPatient;
	}

	private JButton getJButtonPickPatient() {
		if (jButtonPickPatient == null) {
			jButtonPickPatient = new JButton(MessageBundle.getMessage("angal.labnew.findpatient.btn"));
			jButtonPickPatient.setMnemonic(MessageBundle.getMnemonic("angal.labnew.findpatient.btn.key"));
			jButtonPickPatient.setIcon(new ImageIcon("rsc/icons/pick_patient_button.png")); //$NON-NLS-1$
			jButtonPickPatient.setToolTipText(MessageBundle.getMessage("angal.labnew.tooltip.associateapatientwiththisexam")); //$NON-NLS-1$
			jButtonPickPatient.setEnabled(!lockPatient);
            jButtonPickPatient.addActionListener(actionEvent -> {
                if (lockPatient) {
                    return;
                }

                SelectPatient sp = new SelectPatient(this, patientSelected);
                sp.addSelectionListener(this);
                sp.pack();
                sp.setVisible(true);

                patientSelected = sp.getPatient();
            });
		}
		return jButtonPickPatient;
	}

	private JTextField getJTextFieldPatient() {
		if (jTextFieldPatient == null) {
			jTextFieldPatient = new JTextField();
			jTextFieldPatient.setText(""); //$NON-NLS-1$
			jTextFieldPatient.setPreferredSize(PATIENT_DIMENSION);
			jTextFieldPatient.setEditable(!lockPatient);
            jTextFieldPatient.addActionListener(actionEvent -> {
                if (lockPatient) {
                    return;
                }

                SelectPatient selectPatient = new SelectPatient(
                        (JFrame) SwingUtilities.getWindowAncestor(jTextFieldPatient),
                        jTextFieldPatient.getText()
                );

                selectPatient.setVisible(true);

                patientSelected = selectPatient.getPatient();

                if (patientSelected != null) {
                    jTextFieldPatient.setText(patientSelected.getName());
                    patientSelected(patientSelected);
                    if (jButtonTrashPatient != null) {
                        jButtonTrashPatient.setEnabled(!lockPatient);
                    }
                }

                jTextFieldPatient.requestFocus();
            });

		}
		return jTextFieldPatient;
	}

	private JLabel getJLabelPatient() {
		if (jLabelPatient == null) {
			jLabelPatient = new JLabel(MessageBundle.getMessage("angal.common.patient.txt"));
			jLabelPatient.setPreferredSize(LABEL_DIMENSION);
		}
		return jLabelPatient;
	}

	private JPanel getJPanelPatient() {
		if (jPanelPatient == null) {
			jPanelPatient = new JPanel(new FlowLayout(FlowLayout.LEFT));
			jPanelPatient.add(getJLabelPatient());
			jPanelPatient.add(getJTextFieldPatient());
			jPanelPatient.add(getJButtonPickPatient());
			jPanelPatient.add(getJButtonTrashPatient());
			jPanelPatient.add(getJOpdIpdPanel());
		}
		return jPanelPatient;
	}

	private JPanel getJPanelDate() {
		if (jPanelDate == null) {
			jPanelDate = new JPanel(new FlowLayout(FlowLayout.LEFT));
			jPanelDate.add(getJLabelDate());
			jPanelDate.add(getJCalendarDate());
		}
		return jPanelDate;
	}

	private GoodDateTimeSpinnerChooser getJCalendarDate() {
		if (jCalendarDate == null) {
			LocalDateTime labDate = RememberDates.getLastLabExamDate();
			if (labDate == null) {
				labDate = TimeTools.getNow();
			}
			jCalendarDate = new GoodDateTimeSpinnerChooser(labDate);
			jCalendarDate.setMaxDate(java.time.LocalDate.now());
		}
		return jCalendarDate;
	}

	private JPanel getJPanelSouth() {
		if (jPanelSouth == null) {
			jPanelSouth = new JPanel();
			jPanelSouth.setLayout(new BoxLayout(jPanelSouth, BoxLayout.Y_AXIS));
			jPanelSouth.add(getJPanelNote());
			jPanelSouth.add(getJPanelButtons());
		}
		return jPanelSouth;
	}

	private JPanel getJPanelEast() {
		if (jPanelEast == null) {
			jPanelEast = new JPanel();
			jPanelEast.setLayout(new BoxLayout(jPanelEast, BoxLayout.Y_AXIS));
			jPanelEast.add(getJPanelExamButtons());
			jPanelEast.add(getJPanelMaterial());
		}
		return jPanelEast;
	}

	private JPanel getJPanelNorth() {
		if (jPanelNorth == null) {
			jPanelNorth = new JPanel();
			jPanelNorth.setLayout(new BoxLayout(jPanelNorth, BoxLayout.Y_AXIS));
			jPanelNorth.add(getJPanelDate());
			jPanelNorth.add(getJPanelPrescriber());
			jPanelNorth.add(getJPanelPatient());
		}
		return jPanelNorth;
	}

	private JPanel getJPanelPrescriber() {
		JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT));
		panel.setBorder(BorderFactory.createTitledBorder(
				BorderFactory.createLineBorder(Color.LIGHT_GRAY),
				MessageBundle.getMessage("angal.lab.prescriber.title")));

		JLabel label = new JLabel(MessageBundle.getMessage("angal.lab.prescriber.label"));
		label.setPreferredSize(LABEL_DIMENSION);
		panel.add(label);

		jTextFieldPrescriber = new JTextField();
		jTextFieldPrescriber.setPreferredSize(PATIENT_DIMENSION);
		if (MainMenu.getUser() != null) {
			jTextFieldPrescriber.setText(MainMenu.getUser().getUserName());
		}
		panel.add(jTextFieldPrescriber);

		jComboBoxPrescriber = new JComboBox<>();
		jComboBoxPrescriber.setPreferredSize(new Dimension(200, 25));

		String placeholder = MessageBundle.getMessage("angal.lab.prescriber.selectOrType");
		jComboBoxPrescriber.addItem(placeholder);
		jComboBoxPrescriber.setSelectedIndex(0);

		try {
			List<String> prescribers = labManager.getDistinctPrescribers();
			prescribers.forEach(jComboBoxPrescriber::addItem);
		} catch (OHServiceException e) {
			LOGGER.error("Error loading prescribers", e);
		}
		try {
			PrescriberBrowserManager prescriberManager = Context.getApplicationContext().getBean(PrescriberBrowserManager.class);
			for (String name : prescriberManager.getPrescriberNames()) {
				boolean exists = false;
				for (int i = 0; i < jComboBoxPrescriber.getItemCount(); i++) {
					if (name.equals(jComboBoxPrescriber.getItemAt(i))) {
						exists = true;
						break;
					}
				}
				if (!exists) {
					jComboBoxPrescriber.addItem(name);
				}
			}
		} catch (OHServiceException e) {
			LOGGER.error("Error loading managed prescribers", e);
		}

		jComboBoxPrescriber.addActionListener(actionEvent -> {
			String selected = (String) jComboBoxPrescriber.getSelectedItem();
			if (selected != null && !selected.isEmpty() && !selected.equals(placeholder)) {
				jTextFieldPrescriber.setText(selected);
			} else if (selected != null && selected.equals(placeholder)) {
				jTextFieldPrescriber.setText("");
			}
		});

		panel.add(jComboBoxPrescriber);

		if (MainMenu.checkUserGrants("prescriber")) {
			JButton addPrescriberButton = new JButton("+");
			addPrescriberButton.setToolTipText(MessageBundle.getMessage("angal.prescriber.add.tooltip"));
			addPrescriberButton.addActionListener(actionEvent -> {
				PrescriberEdit dialog = new PrescriberEdit(this, new Prescriber(), true);
				dialog.setVisible(true);
				if (dialog.isSaved() && dialog.getSavedPrescriber() != null) {
					String name = dialog.getSavedPrescriber().getName();
					boolean exists = false;
					for (int i = 0; i < jComboBoxPrescriber.getItemCount(); i++) {
						if (name.equals(jComboBoxPrescriber.getItemAt(i))) {
							exists = true;
							break;
						}
					}
					if (!exists) {
						jComboBoxPrescriber.addItem(name);
					}
					jComboBoxPrescriber.setSelectedItem(name);
					jTextFieldPrescriber.setText(name);
				}
			});
			panel.add(addPrescriberButton);
		}

		return panel;
	}

	private JScrollPane getJScrollPaneTable() {
		if (jScrollPaneTable == null) {
			jScrollPaneTable = new JScrollPane();
			jScrollPaneTable.setViewportView(getJTableExams());
		}
		return jScrollPaneTable;
	}

	private JTable getJTableExams() {
		if (jTableExams == null) {
			jTableExams = new JTable();
			jTableModel = new ExamTableModel();
			jTableExams.setModel(jTableModel);
			for (int i = 0; i < examColumnWidth.length; i++) {

				jTableExams.getColumnModel().getColumn(i).setMinWidth(examColumnWidth[i]);
				if (!examResizable[i]) {
					jTableExams.getColumnModel().getColumn(i).setMaxWidth(examColumnWidth[i]);
				}
			}

			jTableExams.getSelectionModel().setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
			ListSelectionModel listSelectionModel = jTableExams.getSelectionModel();
			listSelectionModel.addListSelectionListener(selectionEvent -> {
				// Check that mouse has been released.
				if (!selectionEvent.getValueIsAdjusting()) {
					int selectedRow = jTableExams.getSelectedRow();
					if (selectedRow > -1) {
						selectedLab = (Laboratory) jTableExams.getValueAt(selectedRow, -1);
						jComboBoxMaterial.setSelectedItem(labManager.getMaterialTranslated(selectedLab.getMaterial()));
						jTextAreaNote.setText(selectedLab.getNote());
						jPanelResults = getJPanelResults();
						jComboBoxMaterial.setEnabled(true);
						validate();
						repaint();
					}
				}
			});
		}
		return jTableExams;
	}

	private JPanel getJPanelExamButtons() {
		if (jPanelExamButtons == null) {
			jPanelExamButtons = new JPanel();
			jPanelExamButtons.setLayout(new BoxLayout(jPanelExamButtons, BoxLayout.X_AXIS));
			jPanelExamButtons.add(getJButtonAddBlockExam());
			jPanelExamButtons.add(getJButtonAddExam());
			jPanelExamButtons.add(getJButtonRemoveItem());
		}
		return jPanelExamButtons;
	}

	private JButton getJButtonAddExam() {

		if (jButtonAddExam == null) {
			jButtonAddExam = new JButton(MessageBundle.getMessage("angal.labnew.exam.btn"));
			jButtonAddExam.setMnemonic(MessageBundle.getMnemonic("angal.labnew.exam.btn.key"));
			jButtonAddExam.setIcon(new ImageIcon("rsc/icons/plus_button.png")); //$NON-NLS-1$
			jButtonAddExam.addActionListener(actionEvent -> {
				String mat = "";

				OhTableModelExam<Price> modelOh = new OhTableModelExam<>(exaArray);

				ExamPicker examPicker = new ExamPicker(modelOh);

				examPicker.setSize(300, 400);

				JDialog dialog = new JDialog();
				dialog.setTitle(MessageBundle.getMessage("angal.stat.examslist")); // TODO: use more correct key
				dialog.setLocationRelativeTo(null);
				dialog.setSize(600, 350);
				dialog.setLocationRelativeTo(null);
				dialog.setModal(true);

				examPicker.setParentFrame(dialog);
				dialog.setContentPane(examPicker);
				dialog.setVisible(true);
				dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
				List<Exam> exams = examPicker.getAllSelectedObject();

				Exam exa;
				Laboratory lab;
				boolean alreadyIn;

				if (exams.isEmpty()) {
					return;
				}

				for (Exam exam : exams) {
					alreadyIn = false;
					lab = new Laboratory();
					exa = exam;

					for (Laboratory labItem : examItems) {
						if (labItem.getExam() == exa) {
							MessageDialog.error(this, "angal.labnew.thisexamisalreadypresent");
							alreadyIn = true;
						}
					}
					if (alreadyIn) {
						continue;
					}

					lab.setResult("");
					lab.setExam(exa);
					lab.setMaterial(labManager.getMaterialKey(mat));
					addItem(lab);
				}
			});
		}
		return jButtonAddExam;
	}

	private void addItem(Laboratory lab) {
		examItems.add(lab);
		examResults.add(new ArrayList<>());
		jTableExams.updateUI();
		int index = examItems.size() - 1;
		jTableExams.setRowSelectionInterval(index, index);

	}

	private JButton getJButtonAddBlockExam() {

		if (jButtonAddBlockExam == null) {
			jButtonAddBlockExam = new JButton(MessageBundle.getMessage("angal.common.bloc"));
			jButtonAddBlockExam.setMnemonic(KeyEvent.VK_B);
			jButtonAddBlockExam.setIcon(new ImageIcon("rsc/icons/plus_button.png")); //$NON-NLS-1$
			jButtonAddBlockExam.addActionListener(actionEvent -> {
				List<Block> blockExams;
				try {
					blockExams = blockBrowsingManager.getBlocks();
				} catch (OHServiceException e) {
					OHServiceExceptionUtil.showMessages(e);
					return;
				}

				OhTableModelBlockExam<Price> modelOh = new OhTableModelBlockExam<>(blockExams);

				BlockExamPicker blockExamPicker = new BlockExamPicker(modelOh);

				blockExamPicker.setSize(300, 400);

				JDialog dialog = new JDialog();
				dialog.setTitle(MessageBundle.getMessage("angal.common.bloc"));
				dialog.setLocationRelativeTo(null);
				dialog.setSize(600, 350);
				dialog.setLocationRelativeTo(null);
				dialog.setModal(true);

				blockExamPicker.setParentFrame(dialog);
				dialog.setContentPane(blockExamPicker);
				dialog.setVisible(true);
				dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
				List<Block> selectedBlocks = blockExamPicker.getAllSelectedObject();

				if (selectedBlocks.isEmpty()) {
					return;
				}

				for (Block block : selectedBlocks) {
					List<Exam> blockExamsList;
					try {
						blockExamsList = blockBrowsingManager.getExamWithBlock(block.getCode());
					} catch (OHServiceException e) {
						OHServiceExceptionUtil.showMessages(e);
						continue;
					}
					for (Exam exa : blockExamsList) {
						boolean alreadyIn = false;
						for (Laboratory labItem : examItems) {
							if (labItem.getExam().getCode().equals(exa.getCode())) {
								MessageDialog.error(this, "angal.labnew.thisexamisalreadypresent");
								alreadyIn = true;
							}
						}
						if (alreadyIn) {
							continue;
						}

						Laboratory lab = new Laboratory();
						if (exa.getProcedure() == 1 || exa.getProcedure() == 3) {
							// The exam may not have a default value
							lab.setResult(exa.getDefaultResult());
						} else { // exa.getProcedure() == 2
							lab.setResult(MessageBundle.getMessage("angal.labnew.multipleresults"));
						}
						lab.setExam(exa);
						lab.setMaterial(labManager.getMaterialKey(""));
						addItem(lab);
					}
				}
			});
		}
		return jButtonAddBlockExam;
	}

	private JButton getJButtonRemoveItem() {
		if (jButtonRemoveItem == null) {
			jButtonRemoveItem = new JButton(MessageBundle.getMessage("angal.labnew.remove.btn"));
			jButtonRemoveItem.setMnemonic(MessageBundle.getMnemonic("angal.labnew.remove.btn.key"));
			jButtonRemoveItem.setIcon(new ImageIcon("rsc/icons/delete_button.png")); //$NON-NLS-1$
			jButtonRemoveItem.addActionListener(actionEvent -> {

				int[] selectedRows = jTableExams.getSelectedRows();
				if (selectedRows.length == 0) {
					MessageDialog.error(this, "angal.lab.pleaseselectanexam.msg");
					return;
				}

				if (selectedRows.length > 1) {
					int confirm = MessageDialog.yesNo(this, "angal.labnew.removeexams.fmt.msg", selectedRows.length);
					if (confirm != JOptionPane.YES_OPTION) {
						return;
					}
				}

				int[] modelRows = new int[selectedRows.length];
				for (int i = 0; i < selectedRows.length; i++) {
					modelRows[i] = jTableExams.convertRowIndexToModel(selectedRows[i]);
				}
				java.util.Arrays.sort(modelRows);

				for (int i = modelRows.length - 1; i >= 0; i--) {
					int modelRow = modelRows[i];
					if (modelRow >= 0 && modelRow < examItems.size()) {
						examItems.remove(modelRow);
					}
					if (modelRow >= 0 && modelRow < examResults.size()) {
						examResults.remove(modelRow);
					}
				}

				if (jPanelResults != null) {
					jPanelResults.removeAll();
				}
				jTableExams.clearSelection();
				jTableModel.fireTableDataChanged();
				jTableExams.updateUI();
				jComboBoxMaterial.setEnabled(false);
				repaint();
			});
		}
		return jButtonRemoveItem;
	}

	public class ExamTableModel extends DefaultTableModel {

		@Override
		public Class< ? > getColumnClass(int columnIndex) {
			return examClasses[columnIndex].getClass();
		}

		@Override
		public int getColumnCount() {
			return examColumnNames.length;
		}

		@Override
		public String getColumnName(int columnIndex) {
			return examColumnNames[columnIndex];
		}

		@Override
		public int getRowCount() {
			if (examItems == null) {
				return 0;
			}
			return examItems.size();
		}

		@Override
		public Object getValueAt(int r, int c) {
			Laboratory laboratory = examItems.get(r);
			if (c == -1) {
				return laboratory;
			}
			if (c == 0) {
				return laboratory.getExam().getDescription();
			}
			if (c == 1) {
				return laboratory.getResult();
			}
			return null;
		}

		@Override
		public boolean isCellEditable(int rowIndex, int columnIndex) {
			return false;
		}

		@Override
		public void addTableModelListener(TableModelListener l) {
		}

		@Override
		public void removeTableModelListener(TableModelListener l) {
		}

		@Override
		public void setValueAt(Object value, int rowIndex, int columnIndex) {
		}

	}
}
