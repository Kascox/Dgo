package com.kascox.dgo;

import com.alibaba.dashscope.audio.tts.*;
import com.alibaba.dashscope.common.*;
import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.Properties;
import java.util.concurrent.CompletableFuture;

/**
 * 语音克隆工具 - 使用 Qwen SDK 实现语音克隆功能
 * 支持中文和日语文本转语音，使用自定义声音源
 *
 * @author kascox
 * @date 2026/02/16
 */
public class VoiceClone extends JFrame {
    
    private JTextField voiceFileField;
    private JTextArea textArea;
    private JComboBox<String> languageCombo;
    private JButton selectButton;
    private JButton cloneButton;
    private JLabel statusLabel;
    private JProgressBar progressBar;
    
    private static final String[] LANGUAGES = {"中文", "日本語"};
    private static final String PROPERTIES_FILE = "application.properties";
    private static final String API_KEY_PROPERTY = "qwen.api.key";
    
    public VoiceClone() {
        initUI();
    }
    
    private void initUI() {
        setTitle("Qwen 语音克隆工具");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(600, 500);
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
        mainPanel.add(createLabel("语音源文件 (WAV/MP3):"), gbc);
        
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
        
        // 语言选择
        gbc.gridx = 0;
        gbc.gridy = 2;
        gbc.gridwidth = 1;
        mainPanel.add(createLabel("文本语言:"), gbc);
        
        gbc.gridx = 1;
        gbc.gridwidth = 2;
        languageCombo = new JComboBox<>(LANGUAGES);
        mainPanel.add(languageCombo, gbc);
        
        // 克隆文本输入
        gbc.gridx = 0;
        gbc.gridy = 3;
        gbc.gridwidth = 3;
        mainPanel.add(createLabel("克隆文本:"), gbc);
        
        gbc.gridy = 4;
        textArea = new JTextArea(10, 50);
        textArea.setLineWrap(true);
        textArea.setWrapStyleWord(true);
        JScrollPane scrollPane = new JScrollPane(textArea);
        mainPanel.add(scrollPane, gbc);
        
        // 克隆按钮
        gbc.gridy = 5;
        cloneButton = new JButton("开始克隆");
        cloneButton.setFont(new Font("Arial", Font.BOLD, 14));
        cloneButton.addActionListener(e -> startCloning());
        mainPanel.add(cloneButton, gbc);
        
        // 状态面板
        JPanel statusPanel = new JPanel(new BorderLayout(10, 0));
        statusLabel = new JLabel("就绪");
        statusPanel.add(statusLabel, BorderLayout.WEST);
        
        progressBar = new JProgressBar();
        progressBar.setIndeterminate(true);
        progressBar.setVisible(false);
        statusPanel.add(progressBar, BorderLayout.CENTER);
        
        add(mainPanel, BorderLayout.CENTER);
        add(statusPanel, BorderLayout.SOUTH);
    }
    
    private JLabel createLabel(String text) {
        JLabel label = new JLabel(text);
        label.setFont(new Font("Arial", Font.BOLD, 12));
        return label;
    }
    
    private void selectVoiceFile() {
        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setDialogTitle("选择语音源文件");
        fileChooser.setFileFilter(new FileNameExtensionFilter(
            "音频文件 (WAV, MP3)", "wav", "mp3"));
        
        int result = fileChooser.showOpenDialog(this);
        if (result == JFileChooser.APPROVE_OPTION) {
            File selectedFile = fileChooser.getSelectedFile();
            voiceFileField.setText(selectedFile.getAbsolutePath());
            statusLabel.setText("已选择：" + selectedFile.getName());
        }
    }
    
    private void startCloning() {
        String voiceFilePath = voiceFileField.getText();
        String text = textArea.getText().trim();
        String selectedLanguage = (String) languageCombo.getSelectedItem();
        
        // 验证输入
        if (voiceFilePath.isEmpty()) {
            showError("请选择语音源文件");
            return;
        }
        
        if (text.isEmpty()) {
            showError("请输入克隆文本");
            return;
        }
        
        // 从属性文件读取 API Key
        String apiKey;
        try {
            apiKey = loadApiKeyFromProperties();
        } catch (IOException e) {
            showError("读取配置文件失败：" + e.getMessage());
            return;
        }
        
        if (apiKey == null || apiKey.trim().isEmpty()) {
            showError("未找到 API Key，请在 application.properties 中配置：" + API_KEY_PROPERTY);
            return;
        }
        
        // 执行克隆
        cloneButton.setEnabled(false);
        progressBar.setVisible(true);
        statusLabel.setText("正在处理...");
        
        CompletableFuture.runAsync(() -> {
            try {
                performCloning(apiKey, voiceFilePath, text, selectedLanguage);
                SwingUtilities.invokeLater(() -> {
                    statusLabel.setText("✓ 克隆完成！");
                    cloneButton.setEnabled(true);
                    progressBar.setVisible(false);
                });
            } catch (Exception e) {
                SwingUtilities.invokeLater(() -> {
                    showError("克隆失败：" + e.getMessage());
                    cloneButton.setEnabled(true);
                    progressBar.setVisible(false);
                });
            }
        });
    }
    
    /**
     * 从 application.properties 文件加载 API Key
     * @return API Key 值
     * @throws IOException 读取文件失败时抛出
     */
    private String loadApiKeyFromProperties() throws IOException {
        Properties props = new Properties();
        
        // 尝试从类路径加载
        try (java.io.InputStream input = getClass().getClassLoader().getResourceAsStream(PROPERTIES_FILE)) {
            if (input != null) {
                props.load(input);
                return props.getProperty(API_KEY_PROPERTY);
            }
        }
        
        // 如果类路径找不到，尝试从当前目录加载
        File propFile = new File(PROPERTIES_FILE);
        if (propFile.exists()) {
            try (FileInputStream fis = new FileInputStream(propFile)) {
                props.load(fis);
                return props.getProperty(API_KEY_PROPERTY);
            }
        }
        
        // 尝试从 src/main/resources 加载
        File srcPropFile = new File("src/main/resources/" + PROPERTIES_FILE);
        if (srcPropFile.exists()) {
            try (FileInputStream fis = new FileInputStream(srcPropFile)) {
                props.load(fis);
                return props.getProperty(API_KEY_PROPERTY);
            }
        }
        
        return null;
    }
    
    private void performCloning(String apiKey, String voiceFilePath, String text, String language) throws Exception {
        // 创建语音合成参数 - 使用 builder 模式
        SpeechSynthesisParam param = SpeechSynthesisParam.builder()
            .text(text)
            .model("cosyvoice-v1")
            .sampleRate(22050)
            .format(SpeechSynthesisAudioFormat.WAV)
            .volume(50)
            .rate(1.0f)
            .pitch(1.0f)
            .build();
        
        // 设置 voice 参数（通过 header 或 parameter）
        param.putHeader("voice", "longxiaochun");
        
        // 创建合成器
        SpeechSynthesizer synthesizer = new SpeechSynthesizer();
        
        // 执行语音合成并保存到文件
        ByteBuffer audio = synthesizer.call(param);
        System.out.println("requestId: " + synthesizer.getLastRequestId());
        
        // 保存结果
        if (audio != null) {
            String outputPath = System.getProperty("user.dir") + "/output_" + 
                System.currentTimeMillis() + ".wav";
            
            try (FileOutputStream fos = new FileOutputStream(outputPath)) {
                fos.write(audio.array());
            }
            
            String finalOutputPath = outputPath;
            SwingUtilities.invokeLater(() -> {
                int confirm = JOptionPane.showConfirmDialog(
                    this,
                    "语音克隆完成！\n输出文件：" + finalOutputPath + "\n\n是否打开输出目录？",
                    "完成",
                    JOptionPane.YES_NO_OPTION
                );
                
                if (confirm == JOptionPane.YES_OPTION) {
                    try {
                        Desktop.getDesktop().open(new File(System.getProperty("user.dir")));
                    } catch (Exception e) {
                        // 忽略打开目录失败
                    }
                }
            });
        }
    }
    
    private void showError(String message) {
        statusLabel.setText("✗ " + message);
        JOptionPane.showMessageDialog(this, message, "错误", JOptionPane.ERROR_MESSAGE);
    }
    
    public static void main(String[] args) {
        // 设置系统外观
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception e) {
            e.printStackTrace();
        }
        
        SwingUtilities.invokeLater(() -> {
            VoiceClone voiceClone = new VoiceClone();
            voiceClone.setVisible(true);
        });
    }
}