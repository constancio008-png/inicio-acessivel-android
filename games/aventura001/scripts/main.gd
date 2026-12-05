extends Node3D

const LEVELS := [
	{"name":"Vale dos Sussurros","place":"Floresta antiga","goal":"Encontre o sino de madeira guiando-se pelo som do vento.","beacon":Vector3(0, 0, -17),"color":Color(0.10,0.25,0.18),"tone":0},
	{"name":"Ponte das Correntes","place":"Desfiladeiro e ponte suspensa","goal":"Atravesse a ponte e localize o marco do outro lado.","beacon":Vector3(7, 0, -21),"color":Color(0.20,0.22,0.30),"tone":1},
	{"name":"Ruínas do Eco","place":"Templo esquecido","goal":"Encontre o mecanismo antigo entre as colunas.","beacon":Vector3(-8, 0, -19),"color":Color(0.30,0.22,0.13),"tone":2},
	{"name":"Gruta das Águas","place":"Caverna subterrânea","goal":"Siga o curso da água até a saída iluminada.","beacon":Vector3(5, 0, -24),"color":Color(0.08,0.22,0.30),"tone":3},
	{"name":"Farol do Horizonte","place":"Costa e falésias","goal":"Alcance o farol e conclua a primeira jornada.","beacon":Vector3(0, 0, -28),"color":Color(0.25,0.20,0.16),"tone":4}
]

var level_index := 0
var player: CharacterBody3D
var camera: Camera3D
var beacon_audio: AudioStreamPlayer3D
var ambience_audio: AudioStreamPlayer
var status_label: Label
var objective_label: Label
var direction_label: Label
var move_forward := false
var move_back := false
var turn_left := false
var turn_right := false
var tts_enabled := true
var world_root: Node3D
var ui_root: Control

func _ready() -> void:
	_build_world()
	_build_player()
	_build_interface()
	_start_music()
	_load_level(0)
	_say("Bem-vindo a Aventura 001. Ecos do Horizonte. Use os controles na parte inferior para explorar. O botão localizar informa a direção do objetivo.")
	set_process(true)

func _process(_delta: float) -> void:
	if not is_instance_valid(player):
		return
	var target: Vector3 = LEVELS[level_index]["beacon"]
	var local_target := player.global_transform.basis.inverse() * (target - player.global_position)
	var distance := Vector2(target.x - player.global_position.x, target.z - player.global_position.z).length()
	var angle := rad_to_deg(atan2(local_target.x, -local_target.z))
	var direction := "à frente"
	if angle < -25.0:
		direction = "à esquerda"
	elif angle > 25.0:
		direction = "à direita"
	direction_label.text = "Objetivo: %s • %.0f metros" % [direction, distance]

func _physics_process(delta: float) -> void:
	if not is_instance_valid(player):
		return
	var turn := 0.0
	if turn_left:
		turn += 1.0
	if turn_right:
		turn -= 1.0
	player.rotate_y(turn * delta * 1.8)
	var move := 0.0
	if move_forward:
		move += 1.0
	if move_back:
		move -= 1.0
	var forward := -player.global_transform.basis.z
	player.velocity.x = forward.x * move * 3.2
	player.velocity.z = forward.z * move * 3.2
	player.velocity.y -= 18.0 * delta
	player.move_and_slide()

func _build_world() -> void:
	var env := WorldEnvironment.new()
	var environment := Environment.new()
	environment.background_mode = Environment.BG_SKY
	environment.ambient_light_source = Environment.AMBIENT_SOURCE_COLOR
	environment.ambient_light_color = Color(0.48, 0.55, 0.66)
	environment.ambient_light_energy = 0.65
	env.environment = environment
	add_child(env)
	var sun := DirectionalLight3D.new()
	sun.rotation_degrees = Vector3(-48, -32, 0)
	sun.light_energy = 0.8
	add_child(sun)
	world_root = Node3D.new()
	world_root.name = "World"
	add_child(world_root)

func _build_player() -> void:
	player = CharacterBody3D.new()
	player.name = "Player"
	var collision := CollisionShape3D.new()
	var capsule := CapsuleShape3D.new()
	capsule.radius = 0.38
	capsule.height = 1.7
	collision.shape = capsule
	collision.position.y = 0.85
	player.add_child(collision)
	camera = Camera3D.new()
	camera.position = Vector3(0, 1.55, 0)
	camera.fov = 78
	player.add_child(camera)
	add_child(player)

func _build_interface() -> void:
	var canvas := CanvasLayer.new()
	add_child(canvas)
	ui_root = Control.new()
	ui_root.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	canvas.add_child(ui_root)
	var panel := PanelContainer.new()
	panel.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	panel.add_theme_stylebox_override("panel", _style(Color(0.025,0.04,0.065,0.94), 0))
	ui_root.add_child(panel)
	var margin := MarginContainer.new()
	margin.add_theme_constant_override("margin_left", 24)
	margin.add_theme_constant_override("margin_right", 24)
	margin.add_theme_constant_override("margin_top", 28)
	margin.add_theme_constant_override("margin_bottom", 28)
	panel.add_child(margin)
	var column := VBoxContainer.new()
	column.add_theme_constant_override("separation", 14)
	margin.add_child(column)
	var title := Label.new()
	title.text = "AVENTURA 001"
	title.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	title.add_theme_font_size_override("font_size", 30)
	title.add_theme_color_override("font_color", Color(0.82,0.91,1))
	column.add_child(title)
	status_label = Label.new()
	status_label.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	status_label.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	status_label.add_theme_font_size_override("font_size", 23)
	column.add_child(status_label)
	objective_label = Label.new()
	objective_label.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	objective_label.custom_minimum_size.y = 86
	objective_label.add_theme_font_size_override("font_size", 20)
	column.add_child(objective_label)
	direction_label = Label.new()
	direction_label.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	direction_label.add_theme_font_size_override("font_size", 19)
	direction_label.add_theme_color_override("font_color", Color(0.65,0.88,1))
	column.add_child(direction_label)
	var spacer := Control.new()
	spacer.size_flags_vertical = Control.SIZE_EXPAND_FILL
	column.add_child(spacer)
	_add_button(column, "LOCALIZAR OBJETIVO", _locate_objective, "Informa por voz e som a direção e distância do objetivo.")
	_add_button(column, "INTERAGIR / CONCLUIR", _interact, "Interage com o objetivo quando estiver perto.")
	var row1 := HBoxContainer.new()
	row1.add_theme_constant_override("separation", 10)
	column.add_child(row1)
	_add_button(row1, "VIRAR À ESQUERDA", func(): turn_left = true, "Segure para virar à esquerda.", true)
	_add_button(row1, "VIRAR À DIREITA", func(): turn_right = true, "Segure para virar à direita.", true)
	var row2 := HBoxContainer.new()
	row2.add_theme_constant_override("separation", 10)
	column.add_child(row2)
	_add_button(row2, "AVANÇAR", func(): move_forward = true, "Segure para caminhar para frente.", true)
	_add_button(row2, "RECUAR", func(): move_back = true, "Segure para caminhar para trás.", true)
	_add_button(column, "PAUSAR / AJUDA", _help, "Lê as instruções e informa o nível atual.")
	_add_button(column, "REINICIAR NÍVEL", _restart_level, "Reinicia a posição neste nível.")

func _add_button(parent: Control, caption: String, callback: Callable, hint: String, hold := false) -> void:
	var button := Button.new()
	button.text = caption
	button.tooltip_text = hint
	button.custom_minimum_size = Vector2(0, 62)
	button.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	button.add_theme_font_size_override("font_size", 17)
	button.add_theme_color_override("font_color", Color.WHITE)
	button.add_theme_stylebox_override("normal", _style(Color(0.10,0.24,0.38,1), 12))
	button.add_theme_stylebox_override("pressed", _style(Color(0.18,0.42,0.58,1), 12))
	if hold:
		button.button_down.connect(callback)
		button.button_up.connect(_release_controls)
	else:
		button.pressed.connect(callback)
	parent.add_child(button)

func _release_controls() -> void:
	move_forward = false
	move_back = false
	turn_left = false
	turn_right = false

func _style(color: Color, radius: int) -> StyleBoxFlat:
	var box := StyleBoxFlat.new()
	box.bg_color = color
	box.corner_radius_top_left = radius
	box.corner_radius_top_right = radius
	box.corner_radius_bottom_left = radius
	box.corner_radius_bottom_right = radius
	box.content_margin_left = 12
	box.content_margin_right = 12
	box.content_margin_top = 8
	box.content_margin_bottom = 8
	return box

func _start_music() -> void:
	var music_path := "res://audio/music_theme.wav"
	if ResourceLoader.exists(music_path):
		var music := AudioStreamPlayer.new()
		music.name = "OriginalAtmosphericMusic"
		music.stream = load(music_path)
		if music.stream is AudioStreamWAV:
			music.stream.loop_mode = AudioStreamWAV.LOOP_FORWARD
		music.volume_db = -14.0
		add_child(music)
		music.play()

func _load_level(index: int) -> void:
	level_index = clampi(index, 0, LEVELS.size() - 1)
	for child in world_root.get_children():
		child.queue_free()
	var data: Dictionary = LEVELS[level_index]
	var floor := _make_box(Vector3(0,-0.35,-14), Vector3(24,0.7,52), data["color"])
	world_root.add_child(floor)
	for i in range(12):
		var side := -1.0 if i % 2 == 0 else 1.0
		var z := -3.0 - float(i) * 3.8
		var obstacle := _make_box(Vector3(side * (3.0 + float(i % 3)), 0.9, z), Vector3(0.8,1.8,0.8), data["color"].lightened(0.22))
		world_root.add_child(obstacle)
	var target: Vector3 = data["beacon"]
	var beacon := MeshInstance3D.new()
	var sphere := SphereMesh.new()
	sphere.radius = 0.65
	sphere.height = 1.3
	beacon.mesh = sphere
	beacon.position = target + Vector3(0,1.1,0)
	var material := StandardMaterial3D.new()
	material.albedo_color = Color(0.95,0.72,0.25)
	material.emission_enabled = true
	material.emission = Color(0.95,0.52,0.12)
	material.emission_energy_multiplier = 2.5
	beacon.material_override = material
	world_root.add_child(beacon)
	var light := OmniLight3D.new()
	light.position = beacon.position
	light.light_color = Color(1.0,0.62,0.22)
	light.light_energy = 1.4
	light.omni_range = 9
	world_root.add_child(light)
	_create_audio_beacon(target)
	if is_instance_valid(ambience_audio):
		ambience_audio.queue_free()
	var ambience_path := "res://audio/ambience_%02d.wav" % (level_index + 1)
	if ResourceLoader.exists(ambience_path):
		ambience_audio = AudioStreamPlayer.new()
		ambience_audio.stream = load(ambience_path)
		if ambience_audio.stream is AudioStreamWAV:
			ambience_audio.stream.loop_mode = AudioStreamWAV.LOOP_FORWARD
		ambience_audio.volume_db = -20.0
		add_child(ambience_audio)
		ambience_audio.play()
	player.global_position = Vector3.ZERO
	player.rotation = Vector3.ZERO
	status_label.text = "NÍVEL %d DE 5  •  %s" % [level_index + 1, data["name"]]
	objective_label.text = "%s\n%s" % [data["place"], data["goal"]]
	_say("Nível %d de cinco. %s. %s" % [level_index + 1, data["name"], data["goal"]])

func _make_box(pos: Vector3, size: Vector3, color: Color) -> StaticBody3D:
	var body := StaticBody3D.new()
	body.position = pos
	var mesh := MeshInstance3D.new()
	var shape_mesh := BoxMesh.new()
	shape_mesh.size = size
	mesh.mesh = shape_mesh
	var mat := StandardMaterial3D.new()
	mat.albedo_color = color
	mesh.material_override = mat
	body.add_child(mesh)
	var collision := CollisionShape3D.new()
	var box := BoxShape3D.new()
	box.size = size
	collision.shape = box
	body.add_child(collision)
	return body

func _create_audio_beacon(target: Vector3) -> void:
	if is_instance_valid(beacon_audio):
		beacon_audio.queue_free()
	beacon_audio = AudioStreamPlayer3D.new()
	beacon_audio.name = "SpatialObjectiveBeacon"
	beacon_audio.position = target + Vector3(0,1,0)
	beacon_audio.unit_size = 5.0
	beacon_audio.max_distance = 65.0
	beacon_audio.volume_db = -5.0
	beacon_audio.autoplay = false
	var path := "res://audio/beacon_%02d.wav" % (level_index + 1)
	if ResourceLoader.exists(path):
		beacon_audio.stream = load(path)
		world_root.add_child(beacon_audio)
		beacon_audio.play()

func _locate_objective() -> void:
	var data: Dictionary = LEVELS[level_index]
	var target: Vector3 = data["beacon"]
	var distance := Vector2(target.x - player.global_position.x, target.z - player.global_position.z).length()
	var local_target := player.global_transform.basis.inverse() * (target - player.global_position)
	var angle := rad_to_deg(atan2(local_target.x, -local_target.z))
	var direction := "à frente"
	if angle < -25:
		direction = "à esquerda"
	elif angle > 25:
		direction = "à direita"
	var message := "O objetivo está %s, a aproximadamente %.0f metros." % [direction, distance]
	_say(message)
	_play_ui_sound("res://audio/locate.wav")

func _interact() -> void:
	var target: Vector3 = LEVELS[level_index]["beacon"]
	var distance := player.global_position.distance_to(target)
	if distance > 3.2:
		_say("Ainda está longe. Localize o objetivo e continue explorando.")
		_play_ui_sound("res://audio/denied.wav")
		return
	if level_index < LEVELS.size() - 1:
		_say("Objetivo concluído. Preparando o próximo nível.")
		_load_level(level_index + 1)
	else:
		_say("Parabéns! Você concluiu os cinco níveis da primeira jornada de Ecos do Horizonte.")
		status_label.text = "JORNADA CONCLUÍDA!"
		objective_label.text = "Você completou os cinco níveis. Obrigado por jogar Aventura 001."
		_play_ui_sound("res://audio/success.wav")

func _restart_level() -> void:
	_load_level(level_index)
	_say("Nível reiniciado.")

func _help() -> void:
	var data: Dictionary = LEVELS[level_index]
	_say("Ajuda. Você está no nível %d, %s. %s Use avançar e recuar para caminhar. Use virar à esquerda e virar à direita para mudar de direção. Localizar objetivo informa onde está o destino. Interagir conclui o nível quando você estiver perto." % [level_index + 1, data["name"], data["goal"]])

func _say(message: String) -> void:
	if tts_enabled:
		DisplayServer.tts_speak(message, "", 1.0, 1.0, 1.0)

func _play_ui_sound(path: String) -> void:
	if not ResourceLoader.exists(path):
		return
	var player_audio := AudioStreamPlayer.new()
	player_audio.stream = load(path)
	add_child(player_audio)
	player_audio.finished.connect(player_audio.queue_free)
	player_audio.play()
