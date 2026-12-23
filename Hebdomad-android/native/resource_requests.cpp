#include "port.h"
#include <cstdio>
#include <cstring>
#include <string>

namespace {
struct GameString { const char *data; unsigned length; char local[16]; };
// Preserve the overwritten ARM prologue, then resume the original lookup.
__attribute__((naked, target("arm"))) int original_lookup(const GameString *) {
    __asm__ volatile("push {r4-r11, lr}\nsub sp, sp, #0x5c\nldr pc, 1f\n1: .word 0x2f558\n");
}
int lookup(const GameString *request) {
    int found=original_lookup(request);
    if(found>=0 || !request || !request->data || request->length>120)return found;
    std::string path(request->data,request->length);
    for(char &c:path)if(c=='\\')c='/';
    if(path.compare(0,2,"./")==0)path.erase(0,2);
    int day=0,offset=0;
    if(sscanf(path.c_str(),"day%d/%n",&day,&offset)!=1 || offset<=0 || day<2 || day>7)return found;
    const auto suffix=path.substr(offset);
    const bool script=suffix.size()>4 && suffix.compare(suffix.size()-4,4,".sst")==0;
    const bool room=suffix.size()>4 && suffix.compare(suffix.size()-4,4,".sbp")==0;
    if(!script && !room)return found;
    // SIS stores shared episodes and room geometry in their originating day.
    // Exact requests always win; reuse the latest preceding definition only
    // when that day has no override. Keep the story day and save state intact.
    for(int source=day-1;source>=1;--source){
        const std::string candidate="day"+std::to_string(source)+"/"+suffix;
        GameString resolved{candidate.c_str(),static_cast<unsigned>(candidate.size()),{}};
        found=original_lookup(&resolved);
        if(found>=0){port_log("SIS resource request: %s -> %s",path.c_str(),candidate.c_str());return found;}
    }
    return -1;
}
}
void install_resource_requests(){
    port_patch(0x2f550,reinterpret_cast<void*>(lookup));
    port_log("SIS shared episode/room request resolution installed");
}
