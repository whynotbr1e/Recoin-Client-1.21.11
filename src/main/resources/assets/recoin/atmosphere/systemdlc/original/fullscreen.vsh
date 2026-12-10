#version 150
out vec2 texCoord;
void main() {
vec2 p=vec2((gl_VertexID==1 || gl_VertexID==2)?1.0:0.0,
gl_VertexID >=2?1.0:0.0);
vec2 screenPos=p*2.0 - 1.0;
gl_Position=vec4(screenPos.x,screenPos.y,1.0,1.0);
texCoord=p;
}