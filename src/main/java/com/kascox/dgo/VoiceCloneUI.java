package com.kascox.dgo;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.io.File;
import java.util.List;

/**
 * 语音克隆工具 - 图形界面类
 * 负责 UI 搭建和用户交互
 *
 * @author kascox
 * @date 2026/02/16
 */
public class VoiceCloneUI extends JFrame {

    private JTextField voiceFileField;
    private JTextArea textArea;
    private JComboBox<String> languageCombo;
    private JComboBox<String> voiceCombo;
    private JButton selectButton;
    private JButton enrollButton;
    private JButton cloneButton;
    private JButton refreshVoiceButton;
    private JLabel statusLabel;
    private JProgressBar progressBar;

    private final VoiceCloneService service;
    private static final String[] LANGUAGES = {"中文", "日本語"};

    public VoiceCloneUI() {
        this.service = new VoiceCloneService();
        initUI();
    }

    private void initUI() {
        setTitle("Qwen 语音克隆工具 - qwen3-tts-vc-realtime");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(700, 600);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(10, 10));

        // 主面板
        JPanel mainPanel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(5, 10, 5, 10);
        gbc.gridx = 0;
        gbc.weightx = 1.0;

        // 语音源选择
        gbc.gridy = 0;
        gbc.gridwidth = 3;
        mainPanel.add(createLabel("语音源文件 (WAV/MP3，用于声音复刻):"), gbc);

        gbc.gridy = 1;
        gbc.gridwidth = 2;
        voiceFileField = new JTextField();
        voiceFileField.setEditable(false);
        mainPanel.add(voiceFileField, gbc);

        gbc.gridx = 2;
        gbc.gridwidth = 1;
        selectButton = new JButton("选择文件");
        selectButton.addActionListener(e -> selectVoiceFile());
        mainPanel.add(selectButton, gbc);

        // 声音复刻按钮
        gbc.gridx = 0;
        gbc.gridy = 2;
        gbc.gridwidth = 3;
        enrollButton = new JButton("🎤 创建音色（声音复刻）");
        enrollButton.setFont(new Font("Arial", Font.BOLD, 13));
        enrollButton.addActionListener(e -> enrollVoice());
        mainPanel.add(enrollButton, gbc);

        // 音色选择
        gbc.gridx = 0;
        gbc.gridy = 3;
        gbc.gridwidth = 2;
        mainPanel.add(createLabel("选择音色:"), gbc);

        gbc.gridx = 2;
        refreshVoiceButton = new JButton("🔄 刷新");
        refreshVoiceButton.addActionListener(e -> loadVoiceList());
        mainPanel.add(refreshVoiceButton, gbc);

        gbc.gridx = 0;
        gbc.gridy = 4;
        gbc.gridwidth = 3;
        voiceCombo = new JComboBox<>();
        mainPanel.add(voiceCombo, gbc);

        // 语言选择
        gbc.gridx = 0;
        gbc.gridy = 5;
        gbc.gridwidth = 1;
        mainPanel.add(createLabel("文本语言:"), gbc);

        gbc.gridx = 1;
        gbc.gridwidth = 2;
        languageCombo = new JComboBox<>(LANGUAGES);
        mainPanel.add(languageCombo, gbc);

        // 克隆文本输入
        gbc.gridx = 0;
        gbc.gridy = 6;
        gbc.gridwidth = 3;
        mainPanel.add(createLabel("克隆文本:"), gbc);

        gbc.gridy = 7;
        textArea = new JTextArea(10, 50);
        textArea.setLineWrap(true);
        textArea.setWrapStyleWord(true);
        JScrollPane scrollPane = new JScrollPane(textArea);
        mainPanel.add(scrollPane, gbc);

        // 克隆按钮
        gbc.gridy = 8;
        cloneButton = new JButton("🔊 开始语音合成");
        cloneButton.setFont(new Font("Arial", Font.BOLD, 14));
        cloneButton.addActionListener(e -> startCloning());
        mainPanel.add(cloneButton, gbc);

        // 状态面板
        JPanel statusPanel = new JPanel(new BorderLayout(10, 0));
        statusLabel = new JLabel("就绪 - 请先创建音色或使用已有音色");
        statusPanel.add(statusLabel, BorderLayout.WEST);

        progressBar = new JProgressBar();
        progressBar.setIndeterminate(true);
        progressBar.setVisible(false);
        statusPanel.add(progressBar, BorderLayout.CENTER);

        add(mainPanel, BorderLayout.CENTER);
        add(statusPanel, BorderLayout.SOUTH);

        // 初始化时加载音色列表
        loadVoiceList();
    }

    private JLabel createLabel(String text) {
        JLabel label = new JLabel(text);
        label.setFont(new Font("Arial", Font.BOLD, 12));
        return label;
    }

    private void selectVoiceFile() {
        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setDialogTitle("选择语音源文件");
        fileChooser.setFileFilter(new FileNameExtensionFilter("音频文件 (WAV, MP3)", "wav", "mp3"));

        int result = fileChooser.showOpenDialog(this);
        if (result == JFileChooser.APPROVE_OPTION) {
            File selectedFile = fileChooser.getSelectedFile();
            voiceFileField.setText(selectedFile.getAbsolutePath());
            statusLabel.setText("已选择：" + selectedFile.getName());
        }
    }

    private void loadVoiceList() {
        statusLabel.setText("正在加载音色列表...");
        service.loadVoiceList(
            voices -> {
                List<String> voiceNames = voices.stream()
                    .map(v -> v.name + " (" + v.voice + ")")
                    .toList();
                voiceCombo.setModel(new DefaultComboBoxModel<>(voiceNames.toArray(new String[0])));
                if (voiceNames.isEmpty()) {
                    statusLabel.setText("暂无音色，请先创建音色");
                } else {
                    statusLabel.setText("已加载 " + voiceNames.size() + " 个音色");
                }
            },
            error -> showError(error)
        );
    }

    private void enrollVoice() {
        String voiceFilePath = voiceFileField.getText();
        String voiceName = JOptionPane.showInputDialog(this,
            "请输入音色名称（英文或数字，3-20 个字符）:",
            "创建音色",
            JOptionPane.PLAIN_MESSAGE);

        if (voiceName == null || voiceName.trim().isEmpty()) {
            return;
        }

        voiceName = voiceName.trim();
        if (!voiceName.matches("^[a-zA-Z0-9_-]{3,20}$")) {
            showError("音色名称只能是英文、数字、下划线或中划线，长度 3-20 个字符");
            return;
        }

        if (voiceFilePath.isEmpty()) {
            showError("请选择语音源文件");
            return;
        }

        enrollButton.setEnabled(false);
        progressBar.setVisible(true);
        statusLabel.setText("正在创建音色...");

        service.enrollVoice(
            voiceFilePath,
            voiceName,
            () -> {
                statusLabel.setText("✓ 音色创建成功！");
                enrollButton.setEnabled(true);
                progressBar.setVisible(false);
                loadVoiceList();
            },
            error -> {
                showError(error);
                enrollButton.setEnabled(true);
                progressBar.setVisible(false);
            }
        );
    }

    private void startCloning() {
        String selectedVoiceItem = (String) voiceCombo.getSelectedItem();
        String text = textArea.getText().trim();
        String selectedLanguage = (String) languageCombo.getSelectedItem();

        if (selectedVoiceItem == null || selectedVoiceItem.isEmpty()) {
            showError("请选择音色");
            return;
        }

        // 从显示文本中提取音色名称（格式："name (voice)"）
        String voice = extractVoiceFromCombo(selectedVoiceItem);

        if (text.isEmpty()) {
            showError("请输入克隆文本");
            return;
        }

        cloneButton.setEnabled(false);
        progressBar.setVisible(true);
        statusLabel.setText("正在语音合成...");

        service.synthesizeSpeech(
            voice,
            text,
            selectedLanguage,
            result -> {
                if (result.success) {
                    statusLabel.setText("✓ 语音合成完成！");
                    int confirm = JOptionPane.showConfirmDialog(this,
                        "语音合成完成！\n输出文件：" + result.outputPath + "\n\n是否打开输出目录？",
                        "完成",
                        JOptionPane.YES_NO_OPTION);

                    if (confirm == JOptionPane.YES_OPTION) {
                        try {
                            Desktop.getDesktop().open(new File(System.getProperty("user.dir")));
                        } catch (Exception e) {
                            // 忽略打开目录失败
                        }
                    }
                } else {
                    showError(result.errorMessage);
                }
                cloneButton.setEnabled(true);
                progressBar.setVisible(false);
            },
            error -> {
                showError(error);
                cloneButton.setEnabled(true);
                progressBar.setVisible(false);
            }
        );
    }

    /**
     * 从下拉框显示文本中提取音色名称
     * 格式："name (voice)" -> "voice"
     */
    private String extractVoiceFromCombo(String displayText) {
        int start = displayText.lastIndexOf('(');
        int end = displayText.lastIndexOf(')');
        if (start != -1 && end != -1 && end > start) {
            return displayText.substring(start + 1, end);
        }
        return displayText;
    }

    private void showError(String message) {
        statusLabel.setText("✗ " + message);
        JOptionPane.showMessageDialog(this, message, "错误", JOptionPane.ERROR_MESSAGE);
    }

    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception e) {
            e.printStackTrace();
        }

        SwingUtilities.invokeLater(() -> {
            VoiceCloneUI voiceClone = new VoiceCloneUI();
            voiceClone.setVisible(true);
        });
    }
}
